package cn.or15.vstrade.trade;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.cargo.CargoAffixHelper;
import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoRuntimeSavedData;
import cn.or15.vstrade.cargo.CargoInstanceSnapshot;
import cn.or15.vstrade.compat.FtbQuestCompat;
import cn.or15.vstrade.currency.CurrencyService;
import cn.or15.vstrade.ship.CargoDefinitionSpawner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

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

        String safeSaleSlotKey = safe(saleSlotKey);
        String safeCargoDefinitionId = spawner.displayedCargoDefinitionId(safeSaleSlotKey);
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(safeCargoDefinitionId);
        if (definition == null) {
            return PurchaseResult.failure(Component.translatable("message.cargoverse.cargo_spawn.definition_missing", safeCargoDefinitionId));
        }
        String cargoType = spawner.displayedCargoType(safeSaleSlotKey);
        CargoDefinition.CargoTypeVariant variant = definition.variant(cargoType);

        int licenseExperience = CargoShippingLicenseSavedData.get(level).getExperience(player.getUUID());
        String licenseLevel = CargoShippingLicense.progress(licenseExperience).currentLevel();
        if (!CargoShippingLicense.canPurchase(licenseLevel, definition.cargoLevel())) {
            return PurchaseResult.failure(PurchaseRestriction.LICENSE, Component.translatable(
                "message.cargoverse.purchase.license_locked",
                definition.cargoLevel(),
                licenseLevel
            ));
        }

        List<String> invalidAffixes = invalidAffixes(definition, cargoType);
        if (!invalidAffixes.isEmpty()) {
            return PurchaseResult.failure(Component.translatable("message.cargoverse.cargo_spawn.affix_missing", String.join(", ", invalidAffixes)));
        }

        UUID ownerId = player.getUUID();

        CargoRuntimeSavedData runtime = CargoRuntimeSavedData.get(level);
        if (runtime.countActiveByCargoDefinition(ownerId, safeCargoDefinitionId) >= definition.maxOwned()) {
            return PurchaseResult.failure(PurchaseRestriction.MAX_OWNED, Component.translatable("message.cargoverse.cargo_spawn.max_owned_reached", definition.maxOwned()));
        }

        String paymentItemId = safe(definition.currencyId());
        int price = resolvedPrice(level, spawner, safeSaleSlotKey, safeCargoDefinitionId, definition);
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
        CargoDefinitionSpawner.SpawnResult result = spawner.spawn(
            level,
            safeCargoDefinitionId,
            "",
            cargoType,
            runtimeId,
            ownerId.toString(),
            mergedAffixes(variant),
            new net.minecraft.core.BlockPos(spawner.getSpawnOffsetX(), spawner.getSpawnOffsetY(), spawner.getSpawnOffsetZ())
        );

        if (!result.success()) {
            payment.receipt().refund();
            return PurchaseResult.failure(spawnFailureMessage(result.message()));
        }
        payment.receipt().complete();

        CargoBoxSavedData cargoBoxes = CargoBoxSavedData.get(level);
        if (cargoBoxes != null) {
            cargoBoxes.updatePurchasePrice(result.shipId(), paymentItemId, price);
        }

        long runtimeKey = runtimeKey(runtimeId);
        boolean hasIntegrity = !variant.affixes().isEmpty();
        double initialIntegrity = hasIntegrity ? definition.maxIntegrity() : 0.0D;
        runtime.put(
            ownerId,
            runtimeKey,
            runtimeId,
            safeCargoDefinitionId,
            definition.cargoLevel(),
            safeCargoDefinitionId,
            mergedAffixes(variant),
            result.shipId(),
            result.customName(),
            "active",
            "",
            level.getGameTime(),
            new CompoundTag(),
            initialIntegrity,
            initialIntegrity,
            CargoInstanceSnapshot.capture(definition, cargoType, result.mass(), paymentItemId, price),
            spawner.getBlockPos().getX(),
            spawner.getBlockPos().getY(),
            spawner.getBlockPos().getZ()
        );
        TradePointEconomyHelper.recordPurchase(level, effectiveTradePointId(spawner), safeCargoDefinitionId, cargoType, price);
        FtbQuestCompat.recordPurchase(player, safeCargoDefinitionId);

        return PurchaseResult.success(Component.translatable("message.cargoverse.cargo_spawn.purchased", result.customName(), result.shipId()));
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

    private static long runtimeKey(String runtimeId) {
        try {
            return UUID.fromString(runtimeId).getMostSignificantBits() & Long.MAX_VALUE;
        } catch (IllegalArgumentException ignored) {
            return Math.max(1L, runtimeId.hashCode() & 0x7FFFFFFFL);
        }
    }

    private static String mergedAffixes(CargoDefinition.CargoTypeVariant variant) {
        return CargoAffixHelper.serializeAffixIds(variant.affixes());
    }

    private static List<String> invalidAffixes(CargoDefinition definition, String cargoType) {
        return CargoAffixHelper.parseAffixIds(mergedAffixes(definition.variant(cargoType))).stream()
            .filter(affixId -> definition.inlineAffix(cargoType, affixId) == null)
            .toList();
    }

    private static int resolvedPrice(ServerLevel level, CargoSpawnerBlockEntity spawner, String saleSlotKey, String cargoDefinitionId, CargoDefinition definition) {
        String cargoType = spawner.displayedCargoType(saleSlotKey);
        double tradePointMultiplier = TradePointEconomyHelper.currentBuyModifier(level, effectiveTradePointId(spawner), cargoDefinitionId, cargoType);
        return Math.max(0, (int) Math.round(definition.variant(cargoType).baseBuyPrice() * tradePointMultiplier));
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
