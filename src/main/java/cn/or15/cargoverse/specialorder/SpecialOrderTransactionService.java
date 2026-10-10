package cn.or15.cargoverse.specialorder;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.CargoGoodSnapshot;
import cn.or15.cargoverse.cargo.CargoAffixHelper;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoRemovalHelper;
import cn.or15.cargoverse.blockentity.CargoLocatorBlockEntity;
import cn.or15.cargoverse.currency.CurrencyIds;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.locator.CargoLocatorService;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.ship.CargoContainerSpawnResult;
import cn.or15.cargoverse.ship.CargoContainerSpawner;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.trade.TradePointDefinition;
import cn.or15.cargoverse.trade.TradePointDefinitionReloadListener;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.UUID;

/** Server-authoritative first-version acceptance and delivery transaction. */
public final class SpecialOrderTransactionService {
    private static final int ACTIVE_LIMIT = 3;

    private SpecialOrderTransactionService() {
    }

    public static void tick(MinecraftServer server) {
        if (server == null || server.getTickCount() % 100 != 0) return;
        ServerLevel overworld = server.overworld();
        SpecialOrderSavedData data = SpecialOrderSavedData.get(overworld);
        data.pruneConsumed(overworld.getGameTime() / 24_000L);
        var registrations = cn.or15.cargoverse.trade.TradePointEconomySavedData
            .get(overworld).registrations();
        var definitions = cn.or15.cargoverse.cargo.data.CargoDataReloadListener
            .INSTANCE.snapshot().specialOrders();
        for (SpecialOrderSavedData.Assignment assignment : data.active()) {
            var destination = registrations.get(
                assignment.destinationTradePointId());
            boolean destinationValid = destination != null
                && assignment.dimensionId().equals(destination.dimensionId())
                && definitions.containsKey(assignment.definitionId())
                && !SpecialOrderEndpointSavedData.get(overworld)
                    .forTradePoint(assignment.destinationTradePointId(),
                        SpecialOrderEndpointType.DELIVERY).isEmpty()
                && !cn.or15.cargoverse.locator.CargoLocatorSavedData
                    .get(overworld).entriesFor(CargoLocatorType.SPECIAL_ORDER,
                        assignment.dimensionId(),
                        assignment.destinationTradePointId()).isEmpty();
            boolean active = assignment.deadlineGameTime() == Long.MAX_VALUE
                || overworld.getGameTime() <= assignment.deadlineGameTime();
            if (destinationValid && active) continue;
            CargoRemovalHelper.request(overworld, assignment.containerId());
            data.remove(assignment.id());
        }
    }

    public static Result accept(ServerPlayer player, String tradePointId,
                                SpecialOrderOffer offer) {
        ServerLevel level = player.serverLevel();
        if (offer == null || !tradePointId.equals(offer.sourceTradePointId())) {
            return Result.failure("message.cargoverse.special_order.offer_invalid");
        }
        SpecialOrderSavedData data = SpecialOrderSavedData.get(level);
        if (!PlayerShippingProfileSavedData.get(level).isRegistered(
            player.getUUID())) {
            return Result.failure("message.cargoverse.special_order.license_required");
        }
        if (data.activeFor(player.getUUID()).size() >= ACTIVE_LIMIT) {
            return Result.failure("message.cargoverse.special_order.active_limit");
        }
        if (data.get(offer.id()) != null || data.isConsumed(offer.id())) {
            return Result.failure("message.cargoverse.special_order.offer_invalid");
        }
        if (!(level.getBlockEntity(offer.sourceCheckpoint())
            instanceof CargoLocatorBlockEntity checkpoint)
            || checkpoint.locatorType() != CargoLocatorType.SPECIAL_ORDER) {
            return Result.failure("message.cargoverse.special_order.checkpoint_missing");
        }

        long containerId = CargoInstanceRepository.get(level).allocateId();
        CargoContainerInstance asset = createAsset(level, player, offer,
            containerId);
        List<String> warningAffixes = offer.constraints().stream()
            .filter(constraint -> constraint.runtimeDefinition() != null)
            .map(constraint -> constraint.type().toString())
            .limit(CargoAffixHelper.MAX_AFFIXES).toList();
        CargoContainerSpawnResult spawn = CargoContainerSpawner.spawnSpecial(
            level, asset, checkpoint.offsetOrigin(), offer.shipment().template(),
            offer.shipment().cargoClass().id(), warningAffixes);
        if (!spawn.success()) {
            return Result.failure("message.cargoverse.special_order.spawn_failed");
        }

        ResourceLocation manufacturer = sourceManufacturer(level, tradePointId);
        long deadline = offer.timeLimitTicks() <= 0 ? Long.MAX_VALUE
            : saturatedAdd(level.getGameTime(), offer.timeLimitTicks());
        SpecialOrderSavedData.Assignment assignment =
            new SpecialOrderSavedData.Assignment(offer.id(), offer.definitionId(),
                player.getUUID(), tradePointId,
                offer.destinationTradePointId(), manufacturer,
                level.dimension().location().toString(),
                offer.destinationCheckpoint(), containerId,
                level.getGameTime(), deadline, offer.difficulty(),
                offer.constraints(), offer.voidByteReward(),
                offer.licenseExperienceReward(),
                offer.manufacturerReputationReward(), offer.itemRewards());
        if (!data.add(assignment)) {
            CargoRemovalHelper.request(level, containerId);
            return Result.failure("message.cargoverse.special_order.offer_invalid");
        }
        return Result.success(assignment, offer.shipment().cargoDisplayName());
    }

    public static Result deliver(ServerPlayer player, String tradePointId) {
        return deliver(player, tradePointId, null);
    }

    /** Delivers the selected assignment without allowing one player to claim another player's cargo. */
    public static Result deliver(ServerPlayer player, String tradePointId,
                                 UUID assignmentId) {
        ServerLevel level = player.serverLevel();
        SpecialOrderSavedData data = SpecialOrderSavedData.get(level);
        SpecialOrderSavedData.Assignment assignment = data.activeFor(
                player.getUUID()).stream()
            .filter(value -> tradePointId.equals(value.destinationTradePointId()))
            .filter(value -> assignmentId == null || assignmentId.equals(value.id()))
            .findFirst().orElse(null);
        if (assignment == null) {
            return Result.failure("message.cargoverse.special_order.no_delivery");
        }
        if (!level.dimension().location().toString().equals(
            assignment.dimensionId())) {
            return Result.failure("message.cargoverse.special_order.wrong_destination");
        }
        CargoContainerInstance cargo = CargoInstanceRepository.get(level)
            .findOwnedById(player.getUUID(), assignment.containerId());
        if (cargo == null || cargo.physical() == null || !cargo.hasCargo()
            || !cargo.load().isActive() || cargo.load().integrity() <= 0.0D) {
            return Result.failure("message.cargoverse.special_order.cargo_invalid");
        }
        double minimumIntegrity = assignment.constraints().stream()
            .filter(SpecialOrderConstraintSpec.MinimumIntegrity.class::isInstance)
            .map(SpecialOrderConstraintSpec.MinimumIntegrity.class::cast)
            .mapToDouble(SpecialOrderConstraintSpec.MinimumIntegrity::minimum)
            .max().orElse(0.0D);
        if (cargo.load().integrity() < minimumIntegrity) {
            return Result.failure(
                "message.cargoverse.special_order.integrity_too_low");
        }
        if (!isInsideCheckpoint(level, cargo,
            assignment.destinationCheckpoint())) {
            return Result.failure("message.cargoverse.special_order.cargo_not_at_checkpoint");
        }
        if (assignment.deadlineGameTime() != Long.MAX_VALUE
            && level.getGameTime() > assignment.deadlineGameTime()) {
            return Result.failure("message.cargoverse.special_order.expired");
        }
        if (!CurrencyService.canCredit(player,
            CurrencyIds.VOID_BYTE.toString(), assignment.voidBytes())) {
            return Result.failure("message.cargoverse.special_order.wallet_full");
        }
        var credit = CurrencyService.credit(player,
            CurrencyIds.VOID_BYTE.toString(), assignment.voidBytes());
        if (!credit.success()) {
            return Result.failure("message.cargoverse.special_order.wallet_full");
        }
        if (!CargoRemovalHelper.remove(level, assignment.containerId())) {
            credit.receipt().refund();
            return Result.failure("message.cargoverse.special_order.remove_failed");
        }
        giveItemRewards(player, assignment.itemRewards());
        CargoShippingLicenseSavedData.get(level).addExperience(player.getUUID(),
            assignment.licenseExperience());
        if (assignment.manufacturerId() != null
            && PlayerShippingProfileSavedData.get(level).isRegistered(
            player.getUUID())) {
            PlayerShippingProfileSavedData.get(level).addManufacturerReputation(
                player.getUUID(), assignment.manufacturerId(),
                assignment.manufacturerReputation());
        }
        credit.receipt().complete();
        data.remove(assignment.id());
        return Result.success(assignment, "");
    }

    private static CargoContainerInstance createAsset(ServerLevel level,
                                                       ServerPlayer player,
                                                       SpecialOrderOffer offer,
                                                       long containerId) {
        CargoGoodSnapshot good = new CargoGoodSnapshot(
            "cargoverse:" + offer.shipment().cargoClass().id()
                + "/special_order",
            offer.shipment().cargoDisplayName(), 0.0D, 0, 0.0D, 0.0D,
            offer.shipment().initialIntegrity(), "", "[]");
        CargoLoad load = new CargoLoad(good, 1,
            offer.shipment().initialIntegrity(), new CompoundTag(), "", 0,
            level.getGameTime(), "active", "", 0L);
        CargoContainerSnapshot container = new CargoContainerSnapshot(
            offer.shipment().containerDisplayName(), "",
            offer.shipment().template().toString(), "", "SP", 1, 0,
            offer.shipment().totalMass(),
            List.of(offer.shipment().cargoClass().id()), List.of(), "", 0);
        return new CargoContainerInstance(containerId, player.getUUID(),
            UUID.randomUUID().toString(),
            "cargoverse:special_order/" + offer.id(), container, load, null,
            "active", "", level.getGameTime(), System.currentTimeMillis(),
            offer.sourceCheckpoint());
    }

    private static void giveItemRewards(ServerPlayer player,
                                        List<SpecialOrderDefinition.ResolvedItemReward> rewards) {
        for (SpecialOrderDefinition.ResolvedItemReward reward : rewards) {
            if (!BuiltInRegistries.ITEM.containsKey(reward.item())) continue;
            int remaining = reward.count();
            var item = BuiltInRegistries.ITEM.get(reward.item());
            int stackSize = Math.max(1, item.getDefaultMaxStackSize());
            while (remaining > 0) {
                int count = Math.min(remaining, stackSize);
                ItemStack stack = new ItemStack(item, count);
                if (!player.getInventory().add(stack) && !stack.isEmpty()) {
                    player.drop(stack, false);
                }
                remaining -= count;
            }
        }
    }

    private static ResourceLocation sourceManufacturer(ServerLevel level,
                                                       String tradePointId) {
        String definitionId = TradePointRegistrationService
            .registeredDefinitionId(level, tradePointId);
        TradePointDefinition definition = TradePointDefinitionReloadListener
            .INSTANCE.get(definitionId);
        return definition.manufacturer();
    }

    private static boolean isInsideCheckpoint(ServerLevel level,
                                              CargoContainerInstance cargo,
                                              net.minecraft.core.BlockPos checkpoint) {
        if (!(level.getBlockEntity(checkpoint)
            instanceof CargoLocatorBlockEntity point)
            || point.locatorType() != CargoLocatorType.SPECIAL_ORDER) {
            return false;
        }
        var bounds = point.areaBounds();
        return CargoInstanceRepository.get(level).queryPhysicalBounds(
                bounds.minX, bounds.minY, bounds.minZ,
                bounds.maxX, bounds.maxY, bounds.maxZ).stream()
            .anyMatch(indexed -> indexed.containerId() == cargo.containerId());
    }

    private static long saturatedAdd(long left, long right) {
        return right > 0L && left > Long.MAX_VALUE - right
            ? Long.MAX_VALUE : left + right;
    }

    public record Result(boolean success, String messageKey,
                         SpecialOrderSavedData.Assignment assignment,
                         String cargoDisplayName) {
        static Result success(SpecialOrderSavedData.Assignment assignment,
                              String cargoDisplayName) {
            return new Result(true, "", assignment, cargoDisplayName);
        }

        static Result failure(String messageKey) {
            return new Result(false, messageKey, null, "");
        }
    }
}
