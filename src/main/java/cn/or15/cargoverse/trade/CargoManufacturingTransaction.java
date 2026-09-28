package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.CargoManufacturingPlatformBlockEntity;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoRemovalHelper;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.compat.FtbQuestCompat;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.manufacturing.CargoManufacturingItemMatcher;
import cn.or15.cargoverse.manufacturing.CargoManufacturingOfferService;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.ship.CargoContainerSpawnResult;
import cn.or15.cargoverse.ship.CargoSpawnAreaValidator;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

import static cn.or15.cargoverse.trade.CargoManufacturingPurchaseService.PurchaseRestriction;
import static cn.or15.cargoverse.trade.CargoManufacturingPurchaseService.PurchaseResult;

/** Server-exclusive validation, payment, carried-item consumption and spawn transaction. */
final class CargoManufacturingTransaction {
    private CargoManufacturingTransaction() {
    }

    static Preview preview(ServerPlayer player,
                           CargoManufacturingPlatformBlockEntity platform,
                           ServerLevel level, String saleSlotKey) {
        String tradePointId = safe(platform.getTradePointId());
        if (tradePointId.isBlank()) return Preview.failure(PurchaseRestriction.INVALID_DATA,
            Component.translatable("message.cargoverse.trade_point.unbound"));
        var catalog = CargoManufacturingOfferService.catalog(level, tradePointId);
        var manufacturing = catalog.resolve(safe(saleSlotKey)).orElse(null);
        if (manufacturing == null) return Preview.failure(PurchaseRestriction.INVALID_DATA,
            Component.translatable("message.cargoverse.cargo_spawn.definition_missing", safe(saleSlotKey)));
        var materials = CargoManufacturingItemMatcher.assess(player,
            manufacturing.recipe());
        var spawnPoint = platform.spawnPoint(level).orElse(null);
        BlockPos spawnOrigin = spawnPoint == null
            ? BlockPos.ZERO : spawnPoint.offsetOrigin();
        if (!PlayerShippingProfileSavedData.get(level)
            .isRegistered(player.getUUID())) {
            return Preview.failure(PurchaseRestriction.LICENSE,
                Component.translatable("message.cargoverse.cargo_manufacturing_platform.license_required"),
                tradePointId, manufacturing, materials, spawnOrigin);
        }
        if (spawnPoint == null) return Preview.failure(PurchaseRestriction.INVALID_DATA,
            Component.translatable("message.cargoverse.cargo_manufacturing_platform.missing_spawn_point"),
            tradePointId, manufacturing, materials, spawnOrigin);
        var offer = manufacturing.container();
        var template = level.getStructureManager().get(offer.container().template()).orElse(null);
        if (template == null) return Preview.failure(PurchaseRestriction.INVALID_DATA,
            Component.translatable("message.cargoverse.cargo_spawn.template_missing"),
            tradePointId, manufacturing, materials, spawnOrigin);
        if (!CargoSpawnAreaValidator.fits(spawnPoint.bounds(), template.getSize())) {
            return Preview.failure(PurchaseRestriction.SPAWN_BLOCKED,
                Component.translatable("message.cargoverse.cargo_spawn.spawn_range_small"),
                tradePointId, manufacturing, materials, spawnOrigin);
        }
        var area = CargoSpawnAreaValidator.validate(level, spawnPoint.bounds());
        if (!area.clear()) return Preview.failure(PurchaseRestriction.SPAWN_BLOCKED,
            area.message(), tradePointId, manufacturing, materials, spawnOrigin);

        PurchaseResult accessFailure = validateAccess(player, level, offer,
            manufacturing, catalog.prosperityLevel());
        if (accessFailure != null) return Preview.failure(accessFailure,
            tradePointId, manufacturing, materials, spawnOrigin);
        PurchaseResult paymentFailure = validatePayment(player,
            manufacturing.currencyId(), manufacturing.price());
        if (paymentFailure != null) return Preview.failure(paymentFailure,
            tradePointId, manufacturing, materials, spawnOrigin);

        boolean ready = materials.sufficient();
        return new Preview(ready,
            ready ? PurchaseRestriction.NONE : PurchaseRestriction.MATERIALS,
            Component.translatable(ready
                ? "message.cargoverse.cargo_manufacturing_platform.ready"
                : "message.cargoverse.cargo_manufacturing_platform.missing_materials"),
            tradePointId, manufacturing, materials, spawnOrigin,
            CargoDataReloadListener.INSTANCE.revision());
    }

    static PurchaseResult execute(ServerPlayer player,
                                  CargoManufacturingPlatformBlockEntity platform,
                                  ServerLevel level, String saleSlotKey,
                                  long expectedDataRevision,
                                  String expectedMaterialFingerprint) {
        Preview preview = preview(player, platform, level, saleSlotKey);
        if (preview.dataRevision() != expectedDataRevision
            || !preview.materials().fingerprint().equals(safe(expectedMaterialFingerprint))) {
            return failure(PurchaseRestriction.STALE,
                "message.cargoverse.cargo_manufacturing_platform.order_changed");
        }
        if (!preview.confirmable()) {
            return PurchaseResult.failure(preview.restriction(), preview.message());
        }
        var manufacturing = preview.offer();
        var offer = manufacturing.container();
        String containerDefinitionId = offer.container().id().toString();
        MutationResult mutation = executeMutations(player, platform, level,
            preview.tradePointId(), offer, containerDefinitionId,
            manufacturing.currencyId(), manufacturing.price(), preview.materials(),
            preview.spawnOrigin());
        if (mutation.failure() != null) return mutation.failure();
        CargoContainerSpawnResult result = mutation.spawnResult();
        if (!result.success()) return PurchaseResult.failure(spawnFailureMessage(result.message()));
        FtbQuestCompat.recordPurchase(player, containerDefinitionId);
        return PurchaseResult.success(Component.translatable(
            "message.cargoverse.cargo_spawn.purchased", result.displayName(), result.containerId()));
    }

    private static PurchaseResult validateAccess(ServerPlayer player, ServerLevel level,
                                                  CargoContainerOfferService.Offer offer,
                                                  CargoManufacturingOfferService.Offer manufacturing,
                                                  int prosperityLevel) {
        if (prosperityLevel < manufacturing.requiredProsperityLevel()) {
            return PurchaseResult.failure(PurchaseRestriction.PROSPERITY,
                Component.translatable("message.cargoverse.cargo_manufacturing_platform.prosperity_locked",
                    manufacturing.requiredProsperityLevel()));
        }
        int experience = CargoShippingLicenseSavedData.get(level).getExperience(player.getUUID());
        String license = CargoShippingLicense.progress(experience).currentLevel();
        if (!CargoShippingLicense.canPurchase(license,
            manufacturing.recipe().requiredLicenseLevel())) {
            return PurchaseResult.failure(PurchaseRestriction.LICENSE,
                Component.translatable("message.cargoverse.purchase.license_locked",
                    manufacturing.recipe().requiredLicenseLevel(), license));
        }
        var usage = CargoInstanceRepository.get(level).dispatchPointUsage(player.getUUID(), license);
        if (!usage.canAcquire(offer.container().dispatchPoints())) {
            return PurchaseResult.failure(PurchaseRestriction.DISPATCH_POINTS,
                Component.translatable("message.cargoverse.cargo_spawn.dispatch_points_exceeded",
                    usage.occupied(), usage.budget(), offer.container().dispatchPoints()));
        }
        return null;
    }

    private static PurchaseResult validatePayment(ServerPlayer player, String currencyId, int price) {
        if (price > 0 && !CurrencyService.isValid(currencyId)) {
            return PurchaseResult.failure(PurchaseRestriction.INVALID_DATA,
                Component.translatable("message.cargoverse.cargo_spawn.invalid_currency", currencyId));
        }
        if (CurrencyService.availableValue(player, currencyId) < price) {
            return PurchaseResult.failure(PurchaseRestriction.FUNDS,
                Component.translatable("message.cargoverse.cargo_spawn.not_enough_payment",
                    paymentCostText(currencyId, price)));
        }
        return null;
    }

    private static MutationResult executeMutations(ServerPlayer player,
                                                    CargoManufacturingPlatformBlockEntity platform,
                                                    ServerLevel level, String tradePointId,
                                                    CargoContainerOfferService.Offer offer,
                                                    String containerDefinitionId,
                                                    String currencyId, int price,
                                                    CargoManufacturingItemMatcher.Assessment materialPlan,
                                                    BlockPos spawnOrigin) {
        try (CargoTradeTransaction transaction = new CargoTradeTransaction()) {
            CurrencyService.PaymentResult payment = CurrencyService.take(player, currencyId, price);
            if (!payment.success()) return MutationResult.failure(
                PurchaseResult.failure(PurchaseRestriction.FUNDS,
                    Component.translatable("message.cargoverse.cargo_spawn.not_enough_payment",
                        paymentCostText(currencyId, price))));
            transaction.addCompensation("manufacture.payment_taken", payment.receipt()::refund);

            var materials = CargoManufacturingItemMatcher.consume(player, materialPlan);
            if (!materials.success()) return MutationResult.failure(failure(PurchaseRestriction.STALE,
                "message.cargoverse.cargo_manufacturing_platform.order_changed"));
            transaction.addCompensation("manufacture.materials_consumed", materials::restore);

            CargoInstanceRepository repository = CargoInstanceRepository.get(level);
            CargoContainerInstance asset = newAsset(player, platform, level,
                repository.allocateId(), offer, containerDefinitionId, currencyId, price);
            CargoContainerSpawnResult result = platform.spawnEmptyContainer(level, offer, asset,
                spawnOrigin);
            if (!result.success()) return MutationResult.spawn(result);
            transaction.addCompensation("manufacture.container_spawned", () -> {
                if (!CargoRemovalHelper.remove(level, result.containerId())) {
                    throw new IllegalStateException("Unable to roll back manufactured container "
                        + result.containerId());
                }
            });

            TradePointEconomySavedData pointData = TradePointEconomySavedData.get(level);
            if (pointData == null) return MutationResult.failure(transactionFailure());
            TradePointState beforeAccounting = TradePointDayProcessor.recoveredState(level, tradePointId);
            transaction.apply("manufacture.trade_recorded",
                () -> TradePointTransactionService.recordEquipmentPurchase(level, tradePointId, price),
                () -> pointData.put(beforeAccounting));

            payment.receipt().complete();
            materials.complete();
            transaction.commit();
            return MutationResult.spawn(result);
        } catch (RuntimeException exception) {
            CargoVerseMod.LOGGER.error("Failed to manufacture cargo container {} at trade point {}",
                containerDefinitionId, tradePointId, exception);
            return MutationResult.failure(transactionFailure());
        }
    }

    private static CargoContainerInstance newAsset(ServerPlayer player,
                                                    CargoManufacturingPlatformBlockEntity platform,
                                                    ServerLevel level, long containerId,
                                                    CargoContainerOfferService.Offer offer,
                                                    String containerDefinitionId,
                                                    String currencyId, int price) {
        CargoContainerSnapshot container = new CargoContainerSnapshot(
            offer.displayName(), offer.description(), offer.container().template().toString(),
            offer.manufacturer().id().toString(), offer.container().sizeClass().name(),
            offer.container().dispatchPoints(), offer.stats().capacity(),
            offer.stats().emptyMass(), offer.stats().maxDurability(),
            offer.allowedCargoClasses(), offer.capacityProfiles(), currencyId, price);
        return new CargoContainerInstance(containerId, player.getUUID(), UUID.randomUUID().toString(),
            containerDefinitionId, container, offer.stats().maxDurability(), CargoLoad.EMPTY,
            null, "active", "", level.getGameTime(), System.currentTimeMillis(),
            platform.getBlockPos());
    }

    private static PurchaseResult transactionFailure() {
        return failure(PurchaseRestriction.INVALID_DATA,
            "message.cargoverse.cargo_spawn.transaction_failed");
    }

    private static PurchaseResult failure(PurchaseRestriction restriction, String translationKey) {
        return PurchaseResult.failure(restriction, Component.translatable(translationKey));
    }

    private static Component spawnFailureMessage(String reason) {
        return switch (safe(reason)) {
            case "spawn_area_physics_structure" -> Component.translatable(
                "message.cargoverse.cargo_spawn.spawn_area_physics_structure");
            case "spawn_area_blocked" -> Component.translatable(
                "message.cargoverse.cargo_spawn.spawn_area_blocked_generic");
            case "spawn_area_unloaded" -> Component.translatable(
                "message.cargoverse.cargo_spawn.spawn_area_unloaded");
            case "spawn_area_out_of_bounds" -> Component.translatable(
                "message.cargoverse.cargo_spawn.spawn_area_out_of_bounds");
            case "spawn_area_invalid" -> Component.translatable(
                "message.cargoverse.cargo_spawn.spawn_area_invalid");
            default -> Component.translatable("message.cargoverse.cargo_spawn.spawn_failed", safe(reason));
        };
    }

    private static String paymentCostText(String currencyId, int price) {
        return CurrencyService.displayAbbreviation(currencyId) + " x" + price;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    record Preview(boolean confirmable, PurchaseRestriction restriction, Component message,
                   String tradePointId, CargoManufacturingOfferService.Offer offer,
                   CargoManufacturingItemMatcher.Assessment materials,
                   BlockPos spawnOrigin, long dataRevision) {
        private static Preview failure(PurchaseRestriction restriction, Component message) {
            return new Preview(false, restriction, message, "", null,
                CargoManufacturingItemMatcher.assess(List.of(), null), BlockPos.ZERO,
                CargoDataReloadListener.INSTANCE.revision());
        }

        private static Preview failure(PurchaseResult result) {
            return failure(result.restriction(), result.message());
        }

        private static Preview failure(PurchaseRestriction restriction,
                                       Component message, String tradePointId,
                                       CargoManufacturingOfferService.Offer offer,
                                       CargoManufacturingItemMatcher.Assessment materials,
                                       BlockPos spawnOrigin) {
            return new Preview(false, restriction, message, tradePointId,
                offer, materials, spawnOrigin,
                CargoDataReloadListener.INSTANCE.revision());
        }

        private static Preview failure(PurchaseResult result,
                                       String tradePointId,
                                       CargoManufacturingOfferService.Offer offer,
                                       CargoManufacturingItemMatcher.Assessment materials,
                                       BlockPos spawnOrigin) {
            return failure(result.restriction(), result.message(),
                tradePointId, offer, materials, spawnOrigin);
        }
    }

    private record MutationResult(CargoContainerSpawnResult spawnResult, PurchaseResult failure) {
        private static MutationResult spawn(CargoContainerSpawnResult result) {
            return new MutationResult(result, null);
        }

        private static MutationResult failure(PurchaseResult result) {
            return new MutationResult(null, result);
        }
    }
}
