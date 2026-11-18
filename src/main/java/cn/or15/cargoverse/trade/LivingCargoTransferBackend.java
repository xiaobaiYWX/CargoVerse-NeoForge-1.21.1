package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.entity.*;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;

import java.util.UUID;

/** Species selection uses the same confirmation, claim, revalidation and cancellation lifecycle. */
final class LivingCargoTransferBackend implements CargoTransferBackend {
    public CargoKind kind() {
        return CargoKind.LIVING;
    }

    private LivingCargoService.Preview project(
            ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft) {
        if (!(level.getBlockEntity(draft.terminalPos())
                        instanceof PlayerCargoTerminalBlockEntity terminal)
                || terminal.core() == null
                || !terminal.core().tradePointId().toString().equals(draft.tradePointId())
                || !terminal.isWorldUiStructureValid()
                || !terminal.isWorldUiInteractionAllowed(player)) return null;
        var detected = CargoTerminalDetectionService.detect(level, terminal);
        var asset = CargoInstanceRepository.get(level).findById(draft.containerId());
        if (detected == null || asset == null || detected.containerId() != asset.containerId())
            return null;
        var id = new LivingCargoIdentity(CargoSelectors.entityId(draft.cargoGood()));
        return LivingCargoService.preview(
                level,
                player,
                cn.or15.cargoverse.playertrade.PlayerTradeContext.of(terminal),
                asset,
                id,
                draft.operation() == CargoTransferOrderPacket.Operation.UNLOAD,
                draft.requestedUnits(),
                false);
    }

    public CargoTransferPreview preview(
            ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft) {
        if (!(level.getBlockEntity(draft.terminalPos()) instanceof PlayerCargoTerminalBlockEntity))
            return naturalPreview(player, level, draft);
        var p = project(player, level, draft);
        if (p == null) return null;
        boolean unloading = draft.operation() == CargoTransferOrderPacket.Operation.UNLOAD;
        return new CargoTransferPreview(
                        draft.operation(),
                        p.key(),
                        p.name(),
                        p.amount(),
                        p.mass(),
                        p.current(),
                        p.capacity(),
                        unloading ? -p.amount() : p.amount(),
                        CurrencyService.availableValue(player, CurrencyService.DEFAULT_CURRENCY_ID),
                        unloading ? p.price() : -p.price(),
                        CurrencyService.DEFAULT_CURRENCY_ID,
                        "VB",
                        CargoTransferOrderPacket.Metric.PLAYER_STOCK,
                        p.stock(),
                        unloading ? p.amount() : -p.amount(),
                        Integer.MAX_VALUE,
                        0,
                        0,
                        0,
                        0,
                        0,
                        0,
                        p.allowed(),
                        Component.translatable(
                                p.allowed()
                                        ? "screen.cargoverse.cargo_transfer.ready"
                                        : "message.cargoverse.player_trade_point.reason."
                                                + p.reason()),
                        CargoDataReloadListener.INSTANCE.revision(),
                        1)
                .withNativeFingerprint(p.fingerprint());
    }

    public Outcome commit(ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft) {
        if (!(level.getBlockEntity(draft.terminalPos()) instanceof PlayerCargoTerminalBlockEntity))
            return naturalCommit(player, level, draft);
        return CargoTradeSerialExecutor.execute(
                level,
                () -> {
                    var p = project(player, level, draft);
                    var core =
                            level.getBlockEntity(draft.terminalPos())
                                            instanceof PlayerCargoTerminalBlockEntity terminal
                                    ? cn.or15.cargoverse.playertrade.PlayerTradeContext.of(terminal)
                                    : null;
                    boolean success =
                            p != null
                                    && p.allowed()
                                    && LivingCargoService.commit(level, player, core, p, false);
                    return new Outcome(
                            success,
                            Component.translatable(
                                    "screen.cargoverse.cargo_transfer."
                                            + (success ? "ready" : "failed")));
                });
    }

    private NaturalLivingCargoService.Preview naturalProject(
            ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft) {
        if (draft.request().cargo().kind() != kind()
                || CargoSelectors.kind(draft.cargoGood()) != kind()) return null;
        var asset = CargoInstanceRepository.get(level).findById(draft.containerId());
        var block = level.getBlockEntity(draft.terminalPos());
        PlayerTradePointBlockEntity core = null;
        if (block instanceof PlayerCargoTerminalBlockEntity terminal) {
            core = terminal.core();
            if (core == null
                    || !core.tradePointId().toString().equals(draft.tradePointId())
                    || !terminal.isWorldUiStructureValid()
                    || !terminal.isWorldUiInteractionAllowed(player)) return null;
            var detected = CargoTerminalDetectionService.detect(level, terminal);
            if (detected == null || asset == null || detected.containerId() != asset.containerId())
                return null;
        } else {
            var detected =
                    block instanceof ContainerLoaderBlockEntity loader
                            ? loader.selectedContainer(level)
                            : block instanceof CargoUnloaderBlockEntity unloader
                                    ? unloader.selectedContainer(level)
                                    : null;
            if (detected == null || asset == null || detected.containerId() != asset.containerId())
                return null;
        }
        var id = new LivingCargoIdentity(CargoSelectors.entityId(draft.cargoGood()));
        return NaturalLivingCargoService.preview(
                level,
                player,
                core,
                draft.tradePointId(),
                asset,
                id,
                draft.operation() == CargoTransferOrderPacket.Operation.UNLOAD,
                draft.requestedUnits(),
                false);
    }

    private CargoTransferPreview naturalPreview(
            ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft) {
        var p = naturalProject(player, level, draft);
        if (p == null || p.asset() == null || p.identity() == null) return null;
        boolean unloading = draft.operation() == CargoTransferOrderPacket.Operation.UNLOAD;
        double unitMass =
                unloading && p.asset().hasCargo()
                        ? p.asset().load().content().transport().unitMass()
                        : CargoDataReloadListener.INSTANCE
                                .get()
                                .entityProperties(p.identity().entityType())
                                .orElseThrow()
                                .transport()
                                .unitMass();
        boolean playerPoint =
                level.getBlockEntity(draft.terminalPos()) instanceof PlayerCargoTerminalBlockEntity;
        var acquisition =
                playerPoint
                        ? null
                        : TradePointDayProcessor.recoveredState(level, draft.tradePointId())
                                .resourceCatalog()
                                .acquisition(p.key())
                                .orElse(null);
        var award =
                unloading && p.allowed() && !playerPoint
                        ? NaturalTransportExperienceService.quote(
                                level,
                                draft.tradePointId(),
                                p.asset().load(),
                                p.amount(),
                                acquisition)
                        : NaturalTransportExperienceService.Award.NONE;
        int xp = CargoShippingLicenseSavedData.get(level).getExperience(player.getUUID());
        var progress = CargoShippingLicense.progress(xp);
        int next =
                progress.nextLevel().isBlank()
                        ? 0
                        : CargoNumbers.saturatedAdd(xp, progress.remainingScore());
        double activity =
                unloading && !playerPoint
                        ? TradePointProgressionService.tradeActivityValue(
                                CargoMeasure.ENTITIES.operations(p.amount()),
                                acquisition == null ? 0 : acquisition.unitPrice(),
                                true,
                                TradePointDefinitionResolver.resolve(level, draft.tradePointId()))
                        : 0;
        double third =
                unloading && !playerPoint
                        ? TradePointDayProcessor.recoveredState(level, draft.tradePointId())
                                .currentDayTradeValue()
                        : p.stock();
        return new CargoTransferPreview(
                draft.operation(),
                p.key(),
                p.name(level),
                p.amount(),
                CargoMeasure.ENTITIES.massFor(p.amount(), unitMass),
                p.current(),
                p.capacity(),
                unloading ? -p.amount() : p.amount(),
                CurrencyService.availableValue(player, CurrencyService.DEFAULT_CURRENCY_ID),
                unloading ? p.price() : -p.price(),
                CurrencyService.DEFAULT_CURRENCY_ID,
                CurrencyService.displayAbbreviation(CurrencyService.DEFAULT_CURRENCY_ID),
                playerPoint
                        ? CargoTransferOrderPacket.Metric.PLAYER_STOCK
                        : unloading
                                ? CargoTransferOrderPacket.Metric.TRADE_POINT_CONTRIBUTION
                                : p.stock() == Integer.MAX_VALUE
                                        ? CargoTransferOrderPacket.Metric.UNLIMITED_STOCK
                                        : CargoTransferOrderPacket.Metric.STOCK,
                third,
                playerPoint
                        ? unloading ? p.amount() : -p.amount()
                        : unloading ? activity : -p.amount(),
                p.stockCapacity(),
                playerPoint ? 0 : p.market(),
                playerPoint ? 0 : p.signed(),
                xp,
                award.licenseExperience(),
                next,
                activity,
                p.allowed(),
                Component.translatable(
                        p.allowed()
                                ? "screen.cargoverse.cargo_transfer.ready"
                                : "message.cargoverse.player_trade_point.reason." + p.reason()),
                CargoDataReloadListener.INSTANCE.revision());
    }

    private Outcome naturalCommit(
            ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft) {
        return CargoTradeSerialExecutor.execute(
                level,
                () -> {
                    var p = naturalProject(player, level, draft);
                    var core =
                            level.getBlockEntity(draft.terminalPos())
                                            instanceof PlayerCargoTerminalBlockEntity terminal
                                    ? terminal.core()
                                    : null;
                    boolean success =
                            p != null
                                    && p.allowed()
                                    && NaturalLivingCargoService.commit(
                                            level,
                                            player,
                                            core,
                                            draft.tradePointId(),
                                            p,
                                            draft.operation()
                                                    == CargoTransferOrderPacket.Operation.UNLOAD,
                                            false);
                    return new Outcome(
                            success,
                            Component.translatable(
                                    "screen.cargoverse.cargo_transfer."
                                            + (success ? "ready" : "failed")));
                });
    }

    public CargoTransferOrderPacket result(
            ServerPlayer player,
            ServerLevel level,
            CargoTransferOrderDraft draft,
            UUID token,
            CargoTransferPreview before,
            Component message) {
        var after = CargoInstanceRepository.get(level).findById(draft.containerId());
        long amount = after != null && after.hasCargo() ? after.load().units() : 0;
        return new CargoTransferOrderPacket(
                        draft.terminalPos(),
                        token,
                        draft.operation(),
                        CargoTransferOrderPacket.Phase.RESULT,
                        before.cargoGood(),
                        before.cargoName(),
                        (int) Math.abs(amount - before.containerCurrent()),
                        before.mass(),
                        before.containerCurrent(),
                        before.containerMaximum(),
                        amount - before.containerCurrent(),
                        before.walletCurrent(),
                        CurrencyService.availableValue(player, CurrencyService.DEFAULT_CURRENCY_ID)
                                - before.walletCurrent(),
                        before.currencyName(),
                        before.thirdMetric(),
                        before.thirdCurrent(),
                        before.thirdDelta(),
                        before.thirdMaximum(),
                        before.marketModifier(),
                        before.signedModifier(),
                        before.licenseCurrent(),
                        before.licenseDelta(),
                        before.licenseMaximum(),
                        before.tradePointContribution(),
                        false,
                        message)
                .withOperationStep(1);
    }
}
