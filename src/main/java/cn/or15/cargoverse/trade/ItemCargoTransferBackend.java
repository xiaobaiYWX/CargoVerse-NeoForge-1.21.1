package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.cargo.item.ItemCargoLoads;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.CargoNumbers;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.ItemCargoOption;
import cn.or15.cargoverse.cargo.data.ManufacturerDefinition;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** Item-only storage, quotations and transfer projections behind the shared confirmation lifecycle. */
final class ItemCargoTransferBackend implements CargoTransferBackend {
    private static final String LOAD_REASON =
        "message.cargoverse.container_loader.reason.";
    private static final String UNLOAD_REASON =
        "message.cargoverse.cargo_unloader.reason.";
    private static final String LANG = "screen.cargoverse.cargo_transfer.";

    ItemCargoTransferBackend() {
    }

    @Override public cn.or15.cargoverse.cargo.content.CargoKind kind() { return cn.or15.cargoverse.cargo.content.CargoKind.SOLID; }
    @Override public CargoTransferPreview preview(ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft) {
        return create(player, level, draft);
    }
    @Override public Outcome commit(ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft) {
        if (level.getBlockEntity(draft.terminalPos()) instanceof PlayerCargoTerminalBlockEntity terminal) {
            var result = PlayerTradeTransactionService.transact(player, terminal.core(), terminal,
                draft.cargoGood(), draft.requestedUnits());
            return new Outcome(result.success(), result.message());
        }
        if (draft.operation() == CargoTransferOrderPacket.Operation.LOAD) {
            var result = CargoLoadingService.tryLoadAtTradePoint(player, draft.tradePointId(),
                draft.containerId(), draft.cargoGood(), draft.requestedUnits());
            return new Outcome(result.success(), result.message());
        }
        var result = CargoUnloaderTransactionService.tryUnload(player, draft.tradePointId(),
            draft.containerId(), draft.requestedUnits());
        return new Outcome(result.success(), result.message());
    }
    @Override public CargoTransferOrderPacket result(ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft,
        UUID token, CargoTransferPreview before, Component message) {
        return resultPacket(player, level, draft, token, before, message);
    }

    private static CargoTransferPreview create(ServerPlayer player, ServerLevel level,
                                       CargoTransferOrderDraft draft) {
        if (level.getBlockEntity(draft.terminalPos()) instanceof PlayerCargoTerminalBlockEntity terminal) {
            return playerTransfer(player, terminal, draft);
        }
        return draft.operation() == CargoTransferOrderPacket.Operation.LOAD
            ? loading(player, level, draft)
            : unloading(player, level, draft);
    }

    private static CargoTransferOrderPacket resultPacket(ServerPlayer player,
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
            before.mass(),
            before.containerCurrent(), before.containerMaximum(),
            afterUnits - before.containerCurrent(), before.walletCurrent(),
            afterWallet - before.walletCurrent(), before.currencyName(),
            before.thirdMetric(), before.thirdCurrent(),
            thirdAfter - before.thirdCurrent(), before.thirdMaximum(),
            before.marketModifier(), before.signedModifier(), before.licenseCurrent(),
            before.licenseDelta(), before.licenseMaximum(),
            before.tradePointContribution(), false,
            message).withOperationStep(before.operationStep());
    }

    private static double thirdValue(ServerLevel level, ServerPlayer player,
                                     CargoTransferOrderDraft draft,
                                     CargoTransferPreview before) {
        if (before.thirdMetric() == CargoTransferOrderPacket.Metric.PLAYER_STOCK) {
            var terminal = level.getBlockEntity(draft.terminalPos());
            if (terminal instanceof PlayerCargoTerminalBlockEntity loader && loader.core() != null) {
                loader.core().refreshVaultStock();
                var listing = loader.inventory().listing(draft.cargoGood());
                return listing == null ? 0 : listing.units();
            }
            return before.thirdCurrent();
        }
        if (before.thirdMetric() == CargoTransferOrderPacket.Metric.STOCK) {
            return cn.or15.cargoverse.cargo.content.CargoMeasure.items(before.operationStep()).availableNative(
                TradePointInventoryService.outputUnits(level,draft.tradePointId(),draft.cargoGood()));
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
                    before.transferredUnits() / (double) before.operationStep());
            return contribution.awarded()
                ? PlayerShippingProfileSavedData.get(level)
                    .manufacturerReputation(player.getUUID(),
                        contribution.manufacturer())
                : before.thirdCurrent();
        }
        return TradePointDayProcessor.recoveredState(level,
            draft.tradePointId()).currentDayTradeValue();
    }

    private static CargoTransferPreview playerTransfer(ServerPlayer player,
        PlayerCargoTerminalBlockEntity terminal, CargoTransferOrderDraft draft) {
        var core = terminal.core();
        boolean unloading = draft.operation() == CargoTransferOrderPacket.Operation.UNLOAD;
        var type = unloading ? cn.or15.cargoverse.playertrade.PlayerCargoTerminalType.UNLOADER
            : cn.or15.cargoverse.playertrade.PlayerCargoTerminalType.LOADER;
        if (core == null || !core.tradePointId().toString().equals(draft.tradePointId()) || terminal.terminalType() != type) return null;
        core.refreshVaultStock();
        var preview = PlayerTradeTransactionService.preview(player, core, terminal,
            draft.cargoGood(), draft.requestedUnits());
        var asset = preview.container();
        if (asset == null || asset.containerId() != draft.containerId()) return null;
        if (unloading && asset.hasCargo() && !asset.load().goodId().equals(draft.cargoGood())) return null;
        var good = unloading && asset.hasCargo() && !asset.load().isInvalid() ? ItemCargoLoads.option(asset.load())
            : CargoDataReloadListener.INSTANCE.get().good(ResourceLocation.parse(draft.cargoGood())).orElse(null);
        if (good == null) return null;
        return new CargoTransferPreview(draft.operation(),
            good.id().toString(), good.displayName(), preview.amount(), good.transport().massFor(preview.amount()),
            preview.containerUnits(), preview.containerCapacity(), unloading ? -preview.amount() : preview.amount(),
            CurrencyService.availableValue(player, CurrencyService.DEFAULT_CURRENCY_ID), unloading ? preview.price() : -preview.price(),
            CurrencyService.DEFAULT_CURRENCY_ID, CurrencyService.displayAbbreviation(CurrencyService.DEFAULT_CURRENCY_ID),
            CargoTransferOrderPacket.Metric.PLAYER_STOCK, preview.stock(), unloading ? preview.amount() : -preview.amount(), 0,
            0, 0, 0, 0, 0, 0, preview.allowed(), preview.allowed() ? unloading ? Component.translatable(LANG+"ready") : loadingStatus(asset, good)
                : Component.translatable("message.cargoverse.player_trade_point.reason." + preview.reason()),
            CargoDataReloadListener.INSTANCE.revision()).withOperationStep(good.measure().transferStep());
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
        else if (CargoLoadingRules.loadingReason(asset, good.id().toString()) != null) {
            reason = CargoLoadingRules.loadingReason(asset, good.id().toString());
        } else if (sale == null) reason = "not_sold";
        else if (asset.hasCargo() && !asset.load().cargoGood()
            .equals(good.id().toString())) reason = "other_cargo_loaded";

        int currentUnits = asset.hasCargo() ? asset.load().units() : 0;
        int capacity = CargoLoadingRules.equipment(asset).capacityFor(good.id().toString());
        boolean inventoryTracked = sale != null && sale.createInventory();
        double stock = good.measure().availableNative(TradePointInventoryService.outputUnits(level,
            draft.tradePointId(), good.id().toString()));
        int remainingCapacity = CargoLoadingRules.remainingCapacity(capacity, currentUnits);
        CargoTransactionQuantity.Loading quantity =
            CargoTransactionQuantity.loading(draft.requestedUnits(), stock,
                remainingCapacity, good.measure());
        if (reason == null && quantity.effectiveUnits() <= 0) {
            reason = remainingCapacity <= 0 ? "container_full" : "stock_empty";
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
        long price=0;
        try { price=good.measure().priceFor(units,sale==null?0:sale.unitPrice(),market,signed); }
        catch(ArithmeticException invalid) { reason="invalid_amount"; }
        long wallet = CurrencyService.availableValue(player, currencyId);
        if (reason == null && price > 0 && !CurrencyService.isValid(currencyId)) {
            reason = "invalid_currency";
        } else if (reason == null && wallet < price) {
            reason = "insufficient_funds";
        }
        boolean confirmable = reason == null;
        return new CargoTransferPreview(CargoTransferOrderPacket.Operation.LOAD,
            good.id().toString(), good.displayName(), units, good.transport().massFor(units),
            currentUnits, capacity, units, wallet, -price, currencyId,
            CurrencyService.displayAbbreviation(currencyId),
            inventoryTracked ? CargoTransferOrderPacket.Metric.STOCK
                : CargoTransferOrderPacket.Metric.UNLIMITED_STOCK,
            inventoryTracked ? stock : 0.0D,
            inventoryTracked ? -units : 0.0D, 0.0D,
            market, signed, 0, 0, 0, 0.0D,
            confirmable, confirmable ? loadingStatus(asset, good)
                : Component.translatable(LOAD_REASON + reason), CargoDataReloadListener.INSTANCE.revision()).withOperationStep(good.measure().transferStep());
    }

    private static Component loadingStatus(CargoContainerInstance asset, ItemCargoOption good) {
        var data = CargoDataReloadListener.INSTANCE.get();
        var definition = data.container(ResourceLocation.tryParse(asset.containerDefinitionId())).orElse(null);
        if (definition == null) return Component.translatable(LANG + "ready");
        var properties = good.transport().properties();
        var gaps = cn.or15.cargoverse.cargo.transport.model.TransportPresentation.loadingGaps(properties,definition.transportCapabilities());
        var traits = cn.or15.cargoverse.cargo.transport.model.TransportPresentation.compactTraitKeys(properties);
        if (traits.isEmpty()) return Component.translatable(LANG + "ready");
        var names = Component.empty();
        if (!gaps.isEmpty()) {
            for (int index=0;index<gaps.size();index++) {
                if(index>0) names.append("; ");
                var line=gaps.get(index);
                names.append(Component.translatable(line.key(),line.arguments().toArray()));
            }
            return Component.translatable("transport.cargoverse.loading.gaps",names);
        }
        for(int index=0;index<traits.size();index++) {
            if(index>0) names.append(", ");
            names.append(Component.translatable(traits.get(index)));
        }
        return Component.translatable("transport.cargoverse.loading.advisory",names);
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
        } else if (load.capacityIn(asset.container()) <= 0) {
            reason = "incompatible_container";
        } else if (point.resourceCatalog().acquisition(load.cargoGood())
            .isEmpty()) reason = "not_demanded";

        int units = load.content().measure().transferableAmount(draft.requestedUnits(),load.units(),TradePointAcquisitionLimit.remainingNative(point,load.cargoGood(),load.content().measure()));
        if (reason == null && units <= 0) reason = "invalid_amount";
        if (reason == null && !TradePointAcquisitionLimit.accepts(point,
            load.cargoGood(), units, load.content().measure())) reason = "daily_limit_exceeded";
        double market = TradePointPricingService.currentSellModifier(level,
            draft.tradePointId(), load.cargoGood());
        double signed = ManufacturerTradeService.signedSellModifier(level,
            draft.tradePointId(), player.getUUID());
        var acquisition = point.resourceCatalog().acquisition(load.cargoGood()).orElse(null);
        int unitPrice = acquisition == null ? 0 : acquisition.unitPrice();
        long payout=0;
        try { payout=load.content().measure().priceFor(units,unitPrice,market,signed); }
        catch(ArithmeticException invalid) { reason="invalid_amount"; }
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
                draft.tradePointId(), load.cargoGood(), load.content().measure().operations(units));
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
                unitPrice, load.content().measure().operations(units));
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
            draft.tradePointId(), unitPrice, load.content().measure().operations(units));
        boolean confirmable = reason == null;
        return new CargoTransferPreview(
            CargoTransferOrderPacket.Operation.UNLOAD, load.cargoGood(),
            ItemCargoLoads.option(load).displayName(), units, load.content().transport().massFor(units),
            load.units(), load.capacityIn(asset.container()), -units,
            wallet, payout, currencyId,
            CurrencyService.displayAbbreviation(currencyId), metric,
            thirdCurrent, thirdDelta, thirdMaximum, market, signed,
            licenseCurrent, licenseDelta, licenseMaximum, contribution,
            confirmable,
            Component.translatable(confirmable ? LANG + "ready"
                : UNLOAD_REASON + reason),
            CargoDataReloadListener.INSTANCE.revision()).withOperationStep(load.content().measure().transferStep());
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
                                                 double units) {
        TradePointDefinition definition = TradePointDefinitionResolver.resolve(
            level, tradePointId);
        return TradePointProgressionService.tradeActivityValue(units,
            baseValue, true, definition);
    }

}
