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
import cn.or15.cargoverse.manufacturing.CargoManufacturingMaterialMatcher;
import cn.or15.cargoverse.manufacturing.CargoManufacturingOfferService;
import cn.or15.cargoverse.manufacturing.CargoManufacturingStockSnapshot;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.ship.CargoContainerSpawnResult;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

import static cn.or15.cargoverse.trade.CargoManufacturingPurchaseService.PurchaseRestriction;
import static cn.or15.cargoverse.trade.CargoManufacturingPurchaseService.PurchaseResult;

/** Server-exclusive validation, payment, material consumption and spawn transaction. */
final class CargoManufacturingTransaction {
    private CargoManufacturingTransaction() {
    }

    static PurchaseResult execute(ServerPlayer player,
                                  CargoManufacturingPlatformBlockEntity platform,
                                  ServerLevel level,
                                  String saleSlotKey) {
        if (!PlayerShippingProfileSavedData.get(level)
            .isRegistered(player.getUUID())) {
            return failure(PurchaseRestriction.LICENSE,
                "message.cargoverse.cargo_manufacturing_platform.license_required");
        }
        String tradePointId = safe(platform.getTradePointId());
        if (tradePointId.isBlank()) return failure(
            PurchaseRestriction.INVALID_DATA,
            "message.cargoverse.trade_point.unbound");
        var spawnPoint = platform.spawnPoint(level).orElse(null);
        if (spawnPoint == null) return failure(PurchaseRestriction.INVALID_DATA,
            "message.cargoverse.cargo_manufacturing_platform.missing_spawn_point");

        var catalog = CargoManufacturingOfferService.catalog(level, tradePointId);
        var manufacturing = catalog.resolve(safe(saleSlotKey)).orElse(null);
        if (manufacturing == null) {
            return PurchaseResult.failure(Component.translatable(
                "message.cargoverse.cargo_spawn.definition_missing",
                safe(saleSlotKey)));
        }
        var offer = manufacturing.container();
        String containerDefinitionId = offer.container().id().toString();

        PurchaseResult accessFailure = validateAccess(player, level, offer,
            manufacturing, catalog.prosperityLevel());
        if (accessFailure != null) return accessFailure;

        String currencyId = manufacturing.currencyId();
        int price = manufacturing.price();
        PurchaseResult paymentFailure = validatePayment(player, currencyId,
            price);
        if (paymentFailure != null) return paymentFailure;

        var assessment = CargoManufacturingMaterialMatcher.assess(
            manufacturing.recipe(), CargoDataReloadListener.INSTANCE.get(),
            catalog.stock().amounts());
        if (!assessment.sufficient()) return insufficientStock();
        var materialPlan = CargoManufacturingStockSnapshot.toPersistentUnits(
            assessment.consumption());

        MutationResult mutation = executeMutations(player, platform,
            level, tradePointId, offer, containerDefinitionId, currencyId,
            price, materialPlan, spawnPoint.offsetOrigin());
        if (mutation.failure() != null) return mutation.failure();
        CargoContainerSpawnResult result = mutation.spawnResult();
        if (!result.success()) {
            return PurchaseResult.failure(spawnFailureMessage(result.message()));
        }
        FtbQuestCompat.recordPurchase(player, containerDefinitionId);
        return PurchaseResult.success(Component.translatable(
            "message.cargoverse.cargo_spawn.purchased", result.displayName(),
            result.containerId()));
    }

    private static PurchaseResult validateAccess(
        ServerPlayer player, ServerLevel level,
        CargoContainerOfferService.Offer offer,
        CargoManufacturingOfferService.Offer manufacturing,
        int prosperityLevel
    ) {
        if (prosperityLevel < manufacturing.requiredProsperityLevel()) {
            return PurchaseResult.failure(PurchaseRestriction.PROSPERITY,
                Component.translatable(
                    "message.cargoverse.cargo_manufacturing_platform.prosperity_locked",
                    manufacturing.requiredProsperityLevel()));
        }
        int experience = CargoShippingLicenseSavedData.get(level)
            .getExperience(player.getUUID());
        String license = CargoShippingLicense.progress(experience).currentLevel();
        if (!CargoShippingLicense.canPurchase(license,
            manufacturing.recipe().requiredLicenseLevel())) {
            return PurchaseResult.failure(PurchaseRestriction.LICENSE,
                Component.translatable(
                    "message.cargoverse.purchase.license_locked",
                    manufacturing.recipe().requiredLicenseLevel(), license));
        }
        var usage = CargoInstanceRepository.get(level).dispatchPointUsage(
            player.getUUID(), license);
        if (!usage.canAcquire(offer.container().dispatchPoints())) {
            return PurchaseResult.failure(PurchaseRestriction.DISPATCH_POINTS,
                Component.translatable(
                    "message.cargoverse.cargo_spawn.dispatch_points_exceeded",
                    usage.occupied(), usage.budget(),
                    offer.container().dispatchPoints()));
        }
        return null;
    }

    private static PurchaseResult validatePayment(ServerPlayer player,
                                                  String currencyId,
                                                  int price) {
        if (price > 0 && !CurrencyService.isValid(currencyId)) {
            return PurchaseResult.failure(PurchaseRestriction.INVALID_DATA,
                Component.translatable(
                    "message.cargoverse.cargo_spawn.invalid_payment_item",
                    currencyId));
        }
        if (CurrencyService.availableValue(player, currencyId) < price) {
            return PurchaseResult.failure(PurchaseRestriction.FUNDS,
                Component.translatable(
                    "message.cargoverse.cargo_spawn.not_enough_payment",
                    paymentCostText(currencyId, price)));
        }
        return null;
    }

    private static MutationResult executeMutations(
        ServerPlayer player, CargoManufacturingPlatformBlockEntity platform,
        ServerLevel level, String tradePointId,
        CargoContainerOfferService.Offer offer, String containerDefinitionId,
        String currencyId, int price,
        java.util.Map<String, Double> materialPlan, BlockPos spawnOrigin
    ) {
        try (CargoTradeTransaction transaction = new CargoTradeTransaction()) {
            CurrencyService.PaymentResult payment = CurrencyService.take(
                player, currencyId, price);
            if (!payment.success()) return MutationResult.failure(
                PurchaseResult.failure(PurchaseRestriction.FUNDS,
                    Component.translatable(
                        "message.cargoverse.cargo_spawn.not_enough_payment",
                        paymentCostText(currencyId, price))));
            transaction.addCompensation("manufacture.payment_taken",
                payment.receipt()::refund);

            var materials = TradePointInventoryService.consumeInputUnits(level,
                tradePointId, materialPlan);
            if (!materials.success()) return MutationResult.failure(
                insufficientStock());
            transaction.addCompensation("manufacture.stock_consumed",
                materials.receipt()::restore);

            CargoInstanceRepository repository = CargoInstanceRepository.get(level);
            CargoContainerInstance asset = newAsset(player, platform, level,
                repository.allocateId(), offer, containerDefinitionId,
                currencyId, price);
            CargoContainerSpawnResult result = platform.spawnEmptyContainer(level,
                offer, asset, spawnOrigin);
            if (!result.success()) return MutationResult.spawn(result);
            transaction.addCompensation("manufacture.container_spawned", () -> {
                if (!CargoRemovalHelper.remove(level, result.containerId())) {
                    throw new IllegalStateException(
                        "Unable to roll back manufactured container "
                            + result.containerId());
                }
            });

            TradePointEconomySavedData pointData =
                TradePointEconomySavedData.get(level);
            if (pointData == null) return MutationResult.failure(
                transactionFailure());
            TradePointState beforeAccounting =
                TradePointDayProcessor.recoveredState(level, tradePointId);
            transaction.apply("manufacture.trade_recorded",
                () -> TradePointTransactionService.recordEquipmentPurchase(
                    level, tradePointId, price),
                () -> pointData.put(beforeAccounting));

            payment.receipt().complete();
            materials.receipt().complete();
            transaction.commit();
            return MutationResult.spawn(result);
        } catch (RuntimeException exception) {
            CargoVerseMod.LOGGER.error(
                "Failed to manufacture cargo container {} at trade point {}",
                containerDefinitionId, tradePointId, exception);
            return MutationResult.failure(transactionFailure());
        }
    }

    private static CargoContainerInstance newAsset(
        ServerPlayer player, CargoManufacturingPlatformBlockEntity platform,
        ServerLevel level,
        long containerId, CargoContainerOfferService.Offer offer,
        String containerDefinitionId, String currencyId, int price
    ) {
        CargoContainerSnapshot container = new CargoContainerSnapshot(
            offer.displayName(), offer.description(),
            offer.container().template().toString(),
            offer.manufacturer().id().toString(),
            offer.container().sizeClass().name(),
            offer.container().dispatchPoints(), offer.stats().capacity(),
            offer.stats().emptyMass(), offer.stats().maxDurability(),
            offer.allowedCargoClasses(), offer.capacityProfiles(), currencyId,
            price);
        return new CargoContainerInstance(containerId, player.getUUID(),
            UUID.randomUUID().toString(), containerDefinitionId, container,
            offer.stats().maxDurability(), CargoLoad.EMPTY, null, "active", "",
            level.getGameTime(), System.currentTimeMillis(),
            platform.getBlockPos());
    }

    private static PurchaseResult insufficientStock() {
        return failure(PurchaseRestriction.INPUT_STOCK,
            "message.cargoverse.cargo_spawn.not_enough_stock");
    }

    private static PurchaseResult transactionFailure() {
        return failure(PurchaseRestriction.INVALID_DATA,
            "message.cargoverse.cargo_spawn.transaction_failed");
    }

    private static PurchaseResult failure(PurchaseRestriction restriction,
                                          String translationKey) {
        return PurchaseResult.failure(restriction,
            Component.translatable(translationKey));
    }

    private static Component spawnFailureMessage(String reason) {
        return switch (safe(reason)) {
            case "Cargo spawn area is occupied by a physics structure" ->
                Component.translatable(
                    "message.cargoverse.cargo_spawn.spawn_area_occupied");
            default -> Component.translatable(
                "message.cargoverse.cargo_spawn.spawn_failed", safe(reason));
        };
    }

    private static String paymentCostText(String currencyId, int price) {
        return CurrencyService.displayName(currencyId) + " x" + price;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private record MutationResult(CargoContainerSpawnResult spawnResult,
                                  PurchaseResult failure) {
        private static MutationResult spawn(CargoContainerSpawnResult result) {
            return new MutationResult(result, null);
        }

        private static MutationResult failure(PurchaseResult result) {
            return new MutationResult(null, result);
        }
    }
}
