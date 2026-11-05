package cn.or15.cargoverse.registration;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.manufacturing.builder.CargoBlueprints;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.trade.CargoContainerOfferService;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** One starter blueprint for each registration, chosen by the signing manufacturer. */
public final class StarterBlueprintService {
    public static Info info(ServerPlayer player) {
        var profiles = PlayerShippingProfileSavedData.get(player.serverLevel());
        if (!profiles.isRegistered(player.getUUID())) return null;
        var offer = resolveOffer(profiles.licenseManufacturer(player.getUUID()));
        return offer == null
                ? null
                : new Info(
                        offer.displayName(), offer.stats().capacity(), offer.stats().emptyMass());
    }

    public static ClaimResult claim(ServerPlayer player) {
        var profiles = PlayerShippingProfileSavedData.get(player.serverLevel());
        if (!profiles.isRegistered(player.getUUID()))
            return result(Status.NOT_REGISTERED, "not_registered");
        var entitlement = profiles.starterEntitlement(player.getUUID());
        if (entitlement == null) return result(Status.FAILED, "unavailable");
        if (entitlement.blueprintClaimed()) return result(Status.ALREADY_CLAIMED, "already_owned");
        var offer = resolveOffer(profiles.licenseManufacturer(player.getUUID()));
        if (offer == null) return result(Status.FAILED, "unavailable");
        var recipe =
                CargoDataReloadListener.INSTANCE
                        .get()
                        .manufacturingForContainer(offer.container().id())
                        .orElse(null);
        if (recipe == null) return result(Status.FAILED, "unavailable");
        var blueprint = CargoBlueprints.create(recipe.id().toString());
        if (!profiles.claimStarterBlueprint(player.getUUID()))
            return result(Status.ALREADY_CLAIMED, "already_owned");
        // A blueprint never stacks. Inventory.add may discard overflow in creative mode.
        int slot = player.getInventory().getFreeSlot();
        if (slot >= 0) player.getInventory().setItem(slot, blueprint);
        else player.drop(blueprint, false);
        player.getInventory().setChanged();
        return result(Status.CLAIMED, "claimed");
    }

    private static CargoContainerOfferService.Offer resolveOffer(ResourceLocation manufacturerId) {
        if (manufacturerId == null) return null;
        var manufacturer =
                CargoDataReloadListener.INSTANCE.get().manufacturer(manufacturerId).orElse(null);
        return manufacturer == null || manufacturer.starterContainer() == null
                ? null
                : CargoContainerOfferService.resolve(manufacturer.starterContainer().toString())
                        .orElse(null);
    }

    private static ClaimResult result(Status status, String key) {
        return new ClaimResult(
                status, Component.translatable("message.cargoverse.registration." + key));
    }

    public enum Status {
        CLAIMED,
        ALREADY_CLAIMED,
        NOT_REGISTERED,
        FAILED
    }

    public record ClaimResult(Status status, Component message) {}

    public record Info(String displayName, int capacity, double emptyMass) {}

    private StarterBlueprintService() {}
}
