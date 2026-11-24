package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import net.minecraft.server.level.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;

final class FluidCargoTransferBackend implements CargoTransferBackend {
    public CargoKind kind() { return CargoKind.LIQUID; }
    private FluidCargoService.Preview project(ServerPlayer player,ServerLevel level,CargoTransferOrderDraft draft) {
        if(draft.request().cargo().kind()!=kind() || CargoSelectors.kind(draft.cargoGood())!=kind()) return null;
        var asset=CargoInstanceRepository.get(level).findById(draft.containerId());
        var block=level.getBlockEntity(draft.terminalPos());
        cn.or15.cargoverse.playertrade.PlayerTradeContext core=null;
        if(block instanceof PlayerCargoTerminalBlockEntity terminal) {
            core=cn.or15.cargoverse.playertrade.PlayerTradeContext.of(terminal);
            if(core==null || core.station()==null || !core.station().tradePointId().toString().equals(draft.tradePointId())
                || !terminal.isWorldUiStructureValid() || !terminal.isWorldUiInteractionAllowed(player)) return null;
            var detected=terminal.selectedContainer(level);
            if(detected==null || asset==null || detected.containerId()!=asset.containerId()) return null;
        } else {
            var detected=block instanceof ContainerLoaderBlockEntity loader?loader.selectedContainer(level)
                :block instanceof CargoUnloaderBlockEntity unloader?unloader.selectedContainer(level):null;
            if(detected==null || asset==null || detected.containerId()!=asset.containerId()) return null;
        }
        var id=CargoDataReloadListener.INSTANCE.get().fluid(ResourceLocation.parse(draft.cargoGood())).orElse(null);
        return FluidCargoService.preview(level,player,core,draft.tradePointId(),asset,id,
            draft.operation()==CargoTransferOrderPacket.Operation.UNLOAD,draft.requestedUnits());
    }
    public CargoTransferPreview preview(ServerPlayer player,ServerLevel level,CargoTransferOrderDraft draft) {
        var p=project(player,level,draft); if(p==null || p.asset()==null || p.identity()==null) return null;
        boolean unloading=draft.operation()==CargoTransferOrderPacket.Operation.UNLOAD;
        double unitMass=unloading && p.asset().hasCargo()?p.asset().load().content().transport().unitMass()
            :CargoDataReloadListener.INSTANCE.get().fluidTransport(p.identity().fluidId()).unitMass();
        boolean playerPoint=level.getBlockEntity(draft.terminalPos()) instanceof PlayerCargoTerminalBlockEntity;
        var point = unloading && !playerPoint ? TradePointDayProcessor.recoveredState(level, draft.tradePointId()) : null;
        var acquisition = point == null ? null : point.acquisition(p.key()).orElse(null);
        boolean finiteQuota = acquisition != null && acquisition.dailyLimitEnabled();
        var award=unloading && p.allowed() && !playerPoint?NaturalTransportExperienceService.quote(level,draft.tradePointId(),p.asset().load(),p.amount(),acquisition):NaturalTransportExperienceService.Award.NONE;
        int xp=CargoShippingLicenseSavedData.get(level).getExperience(player.getUUID());
        var progress=CargoShippingLicense.progress(xp);
        int next=progress.nextLevel().isBlank()?0:CargoNumbers.saturatedAdd(xp,progress.remainingScore());
        double activity=unloading && !playerPoint?TradePointProgressionService.tradeActivityValue(CargoMeasure.LIQUID.operations(p.amount()),
            acquisition==null?0:acquisition.unitPrice(),true,TradePointDefinitionResolver.resolve(level,draft.tradePointId())):0;
        double third = point == null ? p.stock() : finiteQuota
            ? TradePointAcquisitionLimit.remainingNative(point, acquisition, CargoMeasure.LIQUID) : 0;
        return new CargoTransferPreview(draft.operation(),p.key(),p.name(level),p.amount(),CargoMeasure.LIQUID.massFor(p.amount(),unitMass),p.current(),p.capacity(),
            unloading?-p.amount():p.amount(),CurrencyService.availableValue(player,CurrencyService.DEFAULT_CURRENCY_ID),unloading?p.price():-p.price(),
            CurrencyService.DEFAULT_CURRENCY_ID,CurrencyService.displayAbbreviation(CurrencyService.DEFAULT_CURRENCY_ID),
            playerPoint?CargoTransferOrderPacket.Metric.PLAYER_STOCK:unloading?(finiteQuota?CargoTransferOrderPacket.Metric.ACQUISITION_REMAINING:CargoTransferOrderPacket.Metric.UNLIMITED_STOCK):p.stock()==Integer.MAX_VALUE?CargoTransferOrderPacket.Metric.UNLIMITED_STOCK:CargoTransferOrderPacket.Metric.STOCK,
            third,playerPoint?unloading?p.amount():-p.amount():unloading?(finiteQuota?-p.amount():0):-p.amount(),p.stockCapacity(),playerPoint?0:p.market(),playerPoint?0:p.signed(),xp,award.licenseExperience(),next,activity,p.allowed(),
            Component.translatable(p.allowed()?"screen.cargoverse.cargo_transfer.ready":"message.cargoverse.player_trade_point.reason."+p.reason()),CargoDataReloadListener.INSTANCE.revision());
    }
    public Outcome commit(ServerPlayer player,ServerLevel level,CargoTransferOrderDraft draft) {
        return CargoTradeSerialExecutor.execute(level,()-> {
            var p=project(player,level,draft);
            var core=level.getBlockEntity(draft.terminalPos()) instanceof PlayerCargoTerminalBlockEntity terminal?cn.or15.cargoverse.playertrade.PlayerTradeContext.of(terminal):null;
            boolean success=p!=null && p.allowed() && FluidCargoService.commit(level,player,core,draft.tradePointId(),p,draft.operation()==CargoTransferOrderPacket.Operation.UNLOAD);
            return new Outcome(success,Component.translatable("screen.cargoverse.cargo_transfer."+(success?"ready":"failed")));
        });
    }
    public CargoTransferOrderPacket result(ServerPlayer player,ServerLevel level,CargoTransferOrderDraft draft,UUID token,CargoTransferPreview before,Component message) {
        var after=CargoInstanceRepository.get(level).findById(draft.containerId());
        long amount=after!=null && after.hasCargo()?after.load().units():0;
        long wallet=CurrencyService.availableValue(player,CurrencyService.DEFAULT_CURRENCY_ID);
        return new CargoTransferOrderPacket(draft.terminalPos(),token,draft.operation(),CargoTransferOrderPacket.Phase.RESULT,before.cargoGood(),before.cargoName(),
            (int)Math.abs(amount-before.containerCurrent()),before.mass(),before.containerCurrent(),before.containerMaximum(),amount-before.containerCurrent(),
            before.walletCurrent(),wallet-before.walletCurrent(),before.currencyName(),before.thirdMetric(),before.thirdCurrent(),before.thirdDelta(),before.thirdMaximum(),before.marketModifier(),before.signedModifier(),
            before.licenseCurrent(),before.licenseDelta(),before.licenseMaximum(),before.tradePointContribution(),false,message).withOperationStep(before.operationStep());
    }
}
