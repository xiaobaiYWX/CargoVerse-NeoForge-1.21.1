package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoNumbers;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.ItemCargoOption;
import cn.or15.cargoverse.cargo.data.ManufacturerDefinition;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** Calculates cargo transfer previews and their post-transaction result values. */
final class CargoTransferPreviewService {
    private static final String LOAD_REASON =
        "message.cargoverse.container_loader.reason.";
    private static final String UNLOAD_REASON =
        "message.cargoverse.cargo_unloader.reason.";
    private static final String LANG = "screen.cargoverse.cargo_transfer.";

    private CargoTransferPreviewService() {
    }

    static CargoTransferPreview create(ServerPlayer player, ServerLevel level,
                                       CargoTransferOrderDraft draft) {
        return draft.operation() == CargoTransferOrderPacket.Operation.LOAD
            ? loading(player, level, draft)
            : unloading(player, level, draft);
    }

    static CargoTransferOrderPacket resultPacket(ServerPlayer player,
                                                  ServerLevel level,
                                                  CargoTransferOrderDraft draft,
                                                  UUID token,
                                                  CargoTransferPreview before,
                                                  Component message) {
        CargoContainerInstance after = CargoInstanceRepository.get(level)
            .findById(draft.containerId());
        long afterUnits = after != null && after.hasCargo()
            ? after.load().units() : 0L;
        long afterWallet = CurrencyService.availableValue(player,
            before.currencyId());
        double thirdAfter = thirdValue(level, player, draft, before);
        return new CargoTransferOrderPacket(draft.terminalPos(), token,
            draft.operation(), CargoTransferOrderPacket.Phase.RESULT,
            before.cargoGood(), before.cargoName(),
            (int)Math.abs(afterUnits - before.containerCurrent()),
            before.unitMass() * Math.abs(afterUnits - before.containerCurrent()),
            before.containerCurrent(), before.containerMaximum(),
            afterUnits - before.containerCurrent(), before.walletCurrent(),
            afterWallet - before.walletCurrent(), before.currencyName(),
            before.thirdMetric(), before.thirdCurrent(),
            thirdAfter - before.thirdCurrent(), before.thirdMaximum(),
            before.marketModifier(), before.signedModifier(), before.licenseCurrent(),
            before.licenseDelta(), before.licenseMaximum(),
            before.tradePointContribution(), false,
            message);
    }

    private static double thirdValue(ServerLevel level, ServerPlayer player,
                                     CargoTransferOrderDraft draft,
                                     CargoTransferPreview before) {
        if (before.thirdMetric() == CargoTransferOrderPacket.Metric.STOCK) {
            return TradePointInventoryService.outputUnits(level,
                draft.tradePointId(), draft.cargoGood());
        }
        if (before.thirdMetric()
            == CargoTransferOrderPacket.Metric.UNLIMITED_STOCK) {
            return before.thirdCurrent();
        }
        if (before.thirdMetric()
            == CargoTransferOrderPacket.Metric.REPUTATION) {
            ManufacturerTradeService.Contribution contribution =
                ManufacturerTradeService.supplyContribution(level,
                    draft.tradePointId(), draft.cargoGood(),
                    before.transferredUnits());
            return contribution.awarded()
                ? PlayerShippingProfileSavedData.get(level)
                    .manufacturerReputation(player.getUUID(),
                        contribution.manufacturer())
                : before.thirdCurrent();
        }
        return TradePointDayProcessor.recoveredState(level,
            draft.tradePointId()).currentDayTradeValue();
    }

    private static CargoTransferPreview loading(ServerPlayer player,
                                                ServerLevel level,
                                                CargoTransferOrderDraft draft) {
        CargoContainerInstance asset = CargoInstanceRepository.get(level)
            .findById(draft.containerId());
        ResourceLocation goodId = ResourceLocation.tryParse(draft.cargoGood());
        ItemCargoOption good = goodId == null ? null
            : CargoDataReloadListener.INSTANCE.get().good(goodId).orElse(null);
        if (asset == null || good == null) return null;

        TradePointState point = TradePointDayProcessor.recoveredState(level,
            draft.tradePointId());
        var sale = point.resourceCatalog().sale(good.id().toString())
            .orElse(null);
        String reason = null;
        if (!PlayerShippingProfileSavedData.get(level)
            .isRegistered(player.getUUID())) reason = "license_required";
        else if (!TradePointRegistrationService.isActive(level,
            draft.tradePointId())) reason = "unbound";
        else if (!asset.ownerId().equals(player.getUUID())) reason = "not_owner";
        else if (!asset.isActive() || asset.isInvalid()
            || asset.hasCargo() && asset.load().isInvalid()) reason = "invalid";
        else if (!asset.container().supports(good.id().toString())) {
            reason = "incompatible_container";
        } else if (sale == null) reason = "not_sold";
        else if (asset.hasCargo() && !asset.load().cargoGood()
            .equals(good.id().toString())) reason = "other_cargo_loaded";

        int currentUnits = asset.hasCargo() ? asset.load().units() : 0;
        int capacity = asset.container().capacityFor(good.id().toString());
        boolean inventoryTracked = sale != null && sale.createInventory();
        double stock = TradePointInventoryService.outputUnits(level,
            draft.tradePointId(), good.id().toString());
        CargoTransactionQuantity.Loading quantity =
            CargoTransactionQuantity.loading(draft.requestedUnits(), stock,
                CargoLoadingRules.remainingCapacity(capacity, currentUnits));
        if (reason == null && quantity.overloaded()) reason = "overload";
        if (reason == null && quantity.effectiveUnits() <= 0) {
            reason = "stock_empty";
        }
        int units = quantity.effectiveUnits();
        double market = TradePointPricingService.currentBuyModifier(level,
            draft.tradePointId(), good.id().toString());
        double signed = ManufacturerTradeService.signedBuyModifier(level,
            draft.tradePointId(), player.getUUID());
        String currencyId = asset.hasCargo()
            && !asset.load().settlementCurrencyId().isBlank()
            ? asset.load().settlementCurrencyId()
            : good.tradeCurrency().toString();
        long price = CargoNumbers.roundedNonNegativeInt(
            (sale == null ? 0 : sale.unitPrice()) * (double)units * market * signed);
        long wallet = CurrencyService.availableValue(player, currencyId);
        if (reason == null && price > 0 && !CurrencyService.isValid(currencyId)) {
            reason = "invalid_currency";
        } else if (reason == null && wallet < price) {
            reason = "insufficient_funds";
        }
        boolean confirmable = reason == null;
        return new CargoTransferPreview(CargoTransferOrderPacket.Operation.LOAD,
            good.id().toString(), good.displayName(), units, good.unitMass(),
            currentUnits, capacity, units, wallet, -price, currencyId,
            CurrencyService.displayAbbreviation(currencyId),
            inventoryTracked ? CargoTransferOrderPacket.Metric.STOCK
                : CargoTransferOrderPacket.Metric.UNLIMITED_STOCK,
            inventoryTracked ? stock : 0.0D,
            inventoryTracked ? -units : 0.0D, 0.0D,
            market, signed, 0, 0, 0, 0.0D,
            confirmable, Component.translatable(confirmable ? LANG + "ready"
                : LOAD_REASON + reason), CargoDataReloadListener.INSTANCE.revision());
    }

    private static CargoTransferPreview unloading(ServerPlayer player,
                                                  ServerLevel level,
                                                  CargoTransferOrderDraft draft) {
        CargoContainerInstance asset = CargoInstanceRepository.get(level)
            .findById(draft.containerId());
        if (asset == null || !asset.hasCargo()) return null;
        CargoLoad load = asset.load();
        // Quarantined loads deliberately have no decodable item identity. Do not
        // attempt to resolve them through the item catalog while building a UI
        // preview; recovery remains an administrative operation.
        if (load.isInvalid()) return null;
        if (!load.cargoGood().equals(draft.cargoGood())) return null;

        TradePointState point = TradePointDayProcessor.recoveredState(level,
            draft.tradePointId());
        String reason = null;
        if (!PlayerShippingProfileSavedData.get(level)
            .isRegistered(player.getUUID())) reason = "license_required";
        else if (!TradePointRegistrationService.isActive(level,
            draft.tradePointId())) reason = "unbound";
        else if (!asset.ownerId().equals(player.getUUID())) reason = "not_owner";
        else if (!asset.isActive() || asset.isInvalid() || load.isInvalid()) {
            reason = "invalid";
        } else if (!asset.container().supports(load.goodId())) {
            reason = "incompatible_container";
        } else if (point.resourceCatalog().acquisition(load.cargoGood())
            .isEmpty()) reason = "not_demanded";

        int units = CargoTransactionQuantity.unloading(draft.requestedUnits(),
            load.units());
        if (reason == null && units <= 0) reason = "invalid_amount";
        if (reason == null && !TradePointAcquisitionLimit.accepts(point,
            load.cargoGood(), units)) reason = "daily_limit_exceeded";
        double market = TradePointPricingService.currentSellModifier(level,
            draft.tradePointId(), load.cargoGood());
        double signed = ManufacturerTradeService.signedSellModifier(level,
            draft.tradePointId(), player.getUUID());
        var acquisition = point.resourceCatalog().acquisition(load.cargoGood()).orElse(null);
        int unitPrice = acquisition == null ? 0 : acquisition.unitPrice();
        long payout = CargoNumbers.roundedNonNegativeInt(unitPrice * (double)units * market * signed);
        String currencyId = load.currencyId();
        long wallet = CurrencyService.availableValue(player, currencyId);
        if (reason == null && payout > 0 && currencyId.isBlank()) {
            reason = "missing_currency";
        } else if (reason == null && payout > 0
            && !CurrencyService.isValid(currencyId)) reason = "invalid_currency";
        else if (reason == null && payout > 0
            && !CurrencyService.canCredit(player, currencyId, payout)) {
            reason = "payment_failed";
        }

        ManufacturerTradeService.Contribution reputation =
            ManufacturerTradeService.supplyContribution(level,
                draft.tradePointId(), load.cargoGood(), units);
        CargoTransferOrderPacket.Metric metric;
        double thirdCurrent;
        double thirdDelta;
        double thirdMaximum;
        if (reputation.awarded()) {
            metric = CargoTransferOrderPacket.Metric.REPUTATION;
            thirdCurrent = PlayerShippingProfileSavedData.get(level)
                .manufacturerReputation(player.getUUID(),
                    reputation.manufacturer());
            thirdDelta = reputation.points();
            thirdMaximum = nextReputationThreshold(
                reputation.manufacturer(), thirdCurrent);
        } else {
            metric = CargoTransferOrderPacket.Metric.TRADE_POINT_CONTRIBUTION;
            thirdCurrent = point.currentDayTradeValue();
            thirdDelta = tradePointContribution(level, draft.tradePointId(),
                unitPrice, units);
            thirdMaximum = 0.0D;
        }
        var experience = reason == null ? NaturalTransportExperienceService.quote(level,
            draft.tradePointId(), load, units, acquisition) : NaturalTransportExperienceService.Award.NONE;
        int licenseDelta = experience.licenseExperience();
        int licenseCurrent = CargoShippingLicenseSavedData.get(level)
            .getExperience(player.getUUID());
        CargoShippingLicense.Progress licenseProgress =
            CargoShippingLicense.progress(licenseCurrent);
        int licenseMaximum = licenseProgress.nextLevel().isBlank() ? 0
            : CargoNumbers.saturatedAdd(licenseCurrent,
                licenseProgress.remainingScore());
        double contribution = tradePointContribution(level,
            draft.tradePointId(), unitPrice, units);
        boolean confirmable = reason == null;
        return new CargoTransferPreview(
            CargoTransferOrderPacket.Operation.UNLOAD, load.cargoGood(),
            load.option().displayName(), units, load.items().transport().unitMass(),
            load.units(), asset.container().capacityFor(load.goodId()), -units,
            wallet, payout, currencyId,
            CurrencyService.displayAbbreviation(currencyId), metric,
            thirdCurrent, thirdDelta, thirdMaximum, market, signed,
            licenseCurrent, licenseDelta, licenseMaximum, contribution,
            confirmable,
            Component.translatable(confirmable ? LANG + "ready"
                : UNLOAD_REASON + reason),
            CargoDataReloadListener.INSTANCE.revision());
    }

    private static double nextReputationThreshold(ResourceLocation manufacturer,
                                                   double current) {
        ManufacturerDefinition definition = CargoDataReloadListener.INSTANCE
            .get().manufacturer(manufacturer).orElse(null);
        if (definition == null) return 0.0D;
        return definition.reputation().levels().stream()
            .mapToDouble(ManufacturerDefinition.ReputationLevel::requiredPoints)
            .filter(threshold -> threshold > current)
            .findFirst().orElse(0.0D);
    }

    private static double tradePointContribution(ServerLevel level,
                                                 String tradePointId,
                                                 double baseValue,
                                                 int units) {
        TradePointDefinition definition = TradePointDefinitionResolver.resolve(
            level, tradePointId);
        return TradePointProgressionService.tradeActivityValue(units,
            baseValue, true, definition);
    }

}
