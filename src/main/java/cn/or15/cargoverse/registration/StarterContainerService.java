package cn.or15.cargoverse.registration;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.LicenseRegistrationTerminalBlockEntity;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.locator.CargoLocatorService;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.ship.CargoContainerSpawner;
import cn.or15.cargoverse.trade.CargoContainerOfferService;
import cn.or15.cargoverse.trade.CargoShippingLicense;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** Resolves, validates and issues the starter container stored in a player's profile. */
public final class StarterContainerService {
    private StarterContainerService() {}

    public static Info info(ServerPlayer player) {
        var profiles = PlayerShippingProfileSavedData.get(player.serverLevel());
        if (!profiles.isRegistered(player.getUUID())) return null;
        var offer = resolveOffer(profiles.starterEntitlement(player.getUUID()));
        return offer == null ? null : new Info(offer.displayName(),
            offer.stats().capacity(), offer.stats().emptyMass());
    }

    public static ClaimResult claim(ServerPlayer player,
                                    LicenseRegistrationTerminalBlockEntity terminal) {
        var level = player.serverLevel();
        var profiles = PlayerShippingProfileSavedData.get(level);
        if (!profiles.isRegistered(player.getUUID())) {
            return result(Status.NOT_REGISTERED, "not_registered");
        }
        var entitlement = profiles.starterEntitlement(player.getUUID());
        if (entitlement == null || entitlement.starterDefinition().isBlank()) {
            return failed("unavailable");
        }
        if (entitlement.containerId() > 0L) {
            return result(Status.ALREADY_OWNED, "already_owned");
        }

        var repository = CargoInstanceRepository.get(level);
        var existing = repository.ownedBy(player.getUUID()).stream()
            .filter(asset -> asset.starterContainer()
                && !repository.isRemovalPending(asset.containerId()))
            .findFirst().orElse(null);
        if (existing != null) {
            profiles.setStarterContainerId(player.getUUID(), existing.containerId());
            return result(Status.ALREADY_OWNED, "already_owned");
        }

        var offer = resolveOffer(entitlement);
        if (offer == null) return failed("unavailable");
        var progress = CargoShippingLicense.progress(
            CargoShippingLicenseSavedData.get(level)
                .getExperience(player.getUUID()));
        var usage = repository.dispatchPointUsage(player.getUUID(),
            progress.currentLevel());
        if (!usage.canAcquire(offer.container().dispatchPoints())) {
            return new ClaimResult(Status.FAILED, Component.translatable(
                "message.cargoverse.cargo_spawn.dispatch_points_exceeded",
                usage.occupied(), usage.budget(),
                offer.container().dispatchPoints()));
        }

        var point = CargoLocatorService.resolveSpawn(level,
            terminal.getSpawnPointId(), terminal.getTradePointId()).orElse(null);
        if (point == null) return failed("missing_spawn_point");
        var template = level.getStructureManager()
            .get(offer.container().template()).orElse(null);
        if (template == null) return failed("unavailable");
        var size = template.getSize();
        if (size.getX() > point.bounds().getXsize()
            || size.getY() > point.bounds().getYsize()
            || size.getZ() > point.bounds().getZsize()) {
            return failed("spawn_range_small");
        }
        BlockPos origin = point.offsetOrigin().offset(
            -size.getX() / 2, 0, -size.getZ() / 2);
        for (BlockPos pos : BlockPos.betweenClosed(origin, origin.offset(
            size.getX() - 1, size.getY() - 1, size.getZ() - 1))) {
            if (!level.isInWorldBounds(pos)
                || !level.getWorldBorder().isWithinBounds(pos)
                || !level.getChunkSource().hasChunk(pos.getX() >> 4,
                    pos.getZ() >> 4)
                || !level.getBlockState(pos).isAir()) {
                return failed("spawn_blocked");
            }
        }

        var equipment = new CargoContainerSnapshot(offer.displayName(),
            offer.description(), offer.container().template().toString(),
            offer.manufacturer().id().toString(),
            offer.container().sizeClass().name(),
            offer.container().dispatchPoints(), offer.stats().capacity(),
            offer.stats().emptyMass(), offer.stats().maxDurability(),
            offer.allowedCargoClasses(), offer.capacityProfiles(), "", 0);
        long id = repository.allocateId();
        var asset = new CargoContainerInstance(id, player.getUUID(),
            UUID.randomUUID().toString(), offer.container().id().toString(),
            equipment, equipment.maxDurability(), CargoLoad.EMPTY, null,
            "active", "", level.getGameTime(), System.currentTimeMillis(),
            terminal.getBlockPos(), true);
        profiles.setStarterContainerId(player.getUUID(), id);
        try {
            var spawn = CargoContainerSpawner.spawn(level, offer, asset,
                point.offsetOrigin(), BlockPos.ZERO);
            if (!spawn.success()) {
                clearUncommittedEntitlement(repository, profiles,
                    player, id);
                return failed("spawn_failed");
            }
        } catch (RuntimeException exception) {
            CargoVerseMod.LOGGER.error(
                "Starter container issuance failed for {}",
                player.getUUID(), exception);
            clearUncommittedEntitlement(repository, profiles, player, id);
            return failed("spawn_failed");
        }
        return result(Status.CLAIMED, "claimed");
    }

    private static CargoContainerOfferService.Offer resolveOffer(
        PlayerShippingProfileSavedData.StarterEntitlement entitlement) {
        if (entitlement == null || entitlement.starterDefinition().isBlank()) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(
            entitlement.starterDefinition());
        if (id == null) return null;
        var starter = CargoDataReloadListener.INSTANCE.snapshot()
            .starterContainers().get(id);
        return starter == null ? null : CargoContainerOfferService.resolve(
            starter.containerDefinition().toString()).orElse(null);
    }

    private static void clearUncommittedEntitlement(
        CargoInstanceRepository repository,
        PlayerShippingProfileSavedData profiles,
        ServerPlayer player,
        long containerId) {
        if (repository.findById(containerId) == null) {
            profiles.setStarterContainerId(player.getUUID(), 0L);
        }
    }

    private static ClaimResult result(Status status, String key) {
        return new ClaimResult(status, message(key));
    }

    private static ClaimResult failed(String key) {
        return result(Status.FAILED, key);
    }

    private static Component message(String key) {
        return Component.translatable("message.cargoverse.registration." + key);
    }

    public enum Status { CLAIMED, ALREADY_OWNED, NOT_REGISTERED, FAILED }

    public record ClaimResult(Status status, Component message) {}

    public record Info(String displayName, int capacity, double emptyMass) {}
}
