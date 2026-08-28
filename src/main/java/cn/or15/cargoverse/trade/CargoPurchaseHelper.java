package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.CargoSpawnerBlockEntity;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.compat.FtbQuestCompat;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.ship.CargoContainerSpawnResult;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;
import java.util.List;

public final class CargoPurchaseHelper {
    private CargoPurchaseHelper() {
    }

    public static PurchaseResult purchase(ServerPlayer player, CargoSpawnerBlockEntity spawner, String saleSlotKey) {
        if (player == null || spawner == null || !(player.level() instanceof ServerLevel level)) {
            return PurchaseResult.failure(Component.translatable("message.cargoverse.cargo_spawn.spawner_missing"));
        }
        if (safe(spawner.getTradePointId()).isBlank()) {
            return PurchaseResult.failure(Component.translatable("message.cargoverse.trade_point.unbound"));
        }

        String safeContainerId = spawner.displayedCargoDefinitionId(safe(saleSlotKey));
        CargoContainerOfferService.Offer offer = CargoContainerOfferService.resolve(safeContainerId).orElse(null);
        if (offer == null) return PurchaseResult.failure(Component.translatable(
            "message.cargoverse.cargo_spawn.definition_missing", safeContainerId));

        int licenseExperience = CargoShippingLicenseSavedData.get(level).getExperience(player.getUUID());
        String licenseLevel = CargoShippingLicense.progress(licenseExperience).currentLevel();
        if (!CargoShippingLicense.canPurchase(licenseLevel, offer.cargoLevel())) {
            return PurchaseResult.failure(PurchaseRestriction.LICENSE, Component.translatable(
                "message.cargoverse.purchase.license_locked",
                offer.cargoLevel(),
                licenseLevel
            ));
        }

        UUID ownerId = player.getUUID();

        CargoInstanceRepository cargoInstances = CargoInstanceRepository.get(level);
        if (cargoInstances.countActive(ownerId, safeContainerId) >= offer.container().maxOwned()) {
            return PurchaseResult.failure(PurchaseRestriction.MAX_OWNED, Component.translatable(
                "message.cargoverse.cargo_spawn.max_owned_reached", offer.container().maxOwned()));
        }

        String paymentItemId = safe(offer.currencyId());
        int price = offer.stats().baseValue();
        if (requiresPayment(paymentItemId, price) && !CurrencyService.isValid(paymentItemId)) {
            return PurchaseResult.failure(PurchaseRestriction.INVALID_DATA, Component.translatable("message.cargoverse.cargo_spawn.invalid_payment_item", paymentItemId));
        }
        if (CurrencyService.availableValue(player, paymentItemId) < price) {
            return PurchaseResult.failure(PurchaseRestriction.FUNDS, Component.translatable("message.cargoverse.cargo_spawn.not_enough_payment", paymentCostText(paymentItemId, price)));
        }

        CurrencyService.PaymentResult payment = CurrencyService.take(player, paymentItemId, price);
        if (!payment.success()) {
            return PurchaseResult.failure(PurchaseRestriction.FUNDS, Component.translatable("message.cargoverse.cargo_spawn.not_enough_payment", paymentCostText(paymentItemId, price)));
        }
        String runtimeId = UUID.randomUUID().toString();
        long containerId = cargoInstances.allocateId();
        CargoContainerSnapshot container = new CargoContainerSnapshot(
            offer.displayName(), offer.description(), offer.container().template().toString(),
            offer.manufacturer().id().toString(), offer.container().sizeClass().name(),
            offer.container().maxOwned(), offer.stats().capacity(),
            offer.stats().emptyMass(), offer.stats().maxDurability(), offer.stats().baseValue(),
            offer.compatibility(), paymentItemId, price);
        CargoContainerInstance asset = new CargoContainerInstance(
            containerId, ownerId, runtimeId, safeContainerId, container, offer.stats().maxDurability(),
            CargoLoad.EMPTY, null, "active", "", level.getGameTime(), System.currentTimeMillis(), spawner.getBlockPos());
        CargoContainerSpawnResult result = spawner.spawnEmptyContainer(level, offer, asset,
            new BlockPos(spawner.getSpawnOffsetX(), spawner.getSpawnOffsetY(), spawner.getSpawnOffsetZ()));

        if (!result.success()) {
            payment.receipt().refund();
            return PurchaseResult.failure(spawnFailureMessage(result.message()));
        }
        payment.receipt().complete();

        TradePointTransactionService.recordEquipmentPurchase(level, effectiveTradePointId(spawner), price);
        FtbQuestCompat.recordPurchase(player, safeContainerId);

        return PurchaseResult.success(Component.translatable("message.cargoverse.cargo_spawn.purchased", result.displayName(), result.containerId()));
    }

    private static Component spawnFailureMessage(String message) {
        if ("Cargo spawn area is occupied by a physics structure".equals(message)) {
            return Component.translatable("message.cargoverse.cargo_spawn.spawn_area_occupied");
        }
        return Component.translatable("message.cargoverse.cargo_spawn.spawn_failed", safe(message));
    }

    public enum PurchaseRestriction {
        NONE, PROSPERITY, LICENSE, FUNDS, OUTPUT_STOCK, MAX_OWNED, INVALID_DATA, SPAWN_BLOCKED
    }

    public record PurchaseResult(boolean success, PurchaseRestriction restriction, Component message) {
        public static PurchaseResult success(Component message) {
            return new PurchaseResult(true, PurchaseRestriction.NONE, message == null ? Component.empty() : message);
        }

        public static PurchaseResult failure(Component message) {
            return failure(PurchaseRestriction.INVALID_DATA, message);
        }

        public static PurchaseResult failure(PurchaseRestriction restriction, Component message) {
            return new PurchaseResult(false, restriction == null ? PurchaseRestriction.INVALID_DATA : restriction,
                message == null ? Component.empty() : message);
        }
    }

    private static boolean requiresPayment(String paymentItemId, int price) {
        return !safe(paymentItemId).isBlank() && price > 0;
    }

    private static String paymentCostText(String paymentItemId, int price) {
        return CurrencyService.displayName(paymentItemId) + " x" + price;
    }

    private static String effectiveTradePointId(CargoSpawnerBlockEntity spawner) {
        String tradePointId = safe(spawner.getTradePointId());
        return tradePointId;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
