package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.entity.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import net.minecraft.server.level.*;
import net.minecraft.network.chat.Component;
import java.util.UUID;

/** Species selection uses the same confirmation, claim, revalidation and cancellation lifecycle. */
final class LivingCargoTransferBackend implements CargoTransferBackend {
    public CargoKind kind() { return CargoKind.LIVING; }
    private LivingCargoService.Preview project(ServerPlayer player,ServerLevel level,CargoTransferOrderDraft draft) {
        if(!(level.getBlockEntity(draft.terminalPos()) instanceof PlayerCargoTerminalBlockEntity terminal)
            ||terminal.core()==null||!terminal.core().tradePointId().toString().equals(draft.tradePointId())
            ||!terminal.isWorldUiStructureValid()||!terminal.isWorldUiInteractionAllowed(player))return null;
        var detected=CargoTerminalDetectionService.detect(level,terminal);
        var asset=CargoInstanceRepository.get(level).findById(draft.containerId());
        if(detected==null||asset==null||detected.containerId()!=asset.containerId())return null;
        var id=new LivingCargoIdentity(CargoSelectors.entityId(draft.cargoGood()));
        return LivingCargoService.preview(level,player,terminal.core(),asset,id,
            draft.operation()==CargoTransferOrderPacket.Operation.UNLOAD,draft.requestedUnits(),false);
    }
    public CargoTransferPreview preview(ServerPlayer player,ServerLevel level,CargoTransferOrderDraft draft) {
        var p=project(player,level,draft);if(p==null)return null;
        boolean unloading=draft.operation()==CargoTransferOrderPacket.Operation.UNLOAD;
        return new CargoTransferPreview(draft.operation(),p.key(),p.name(),p.amount(),p.mass(),p.current(),p.capacity(),
            unloading?-p.amount():p.amount(),CurrencyService.availableValue(player,CurrencyService.DEFAULT_CURRENCY_ID),unloading?p.price():-p.price(),
            CurrencyService.DEFAULT_CURRENCY_ID,"VB",CargoTransferOrderPacket.Metric.PLAYER_STOCK,p.stock(),unloading?p.amount():-p.amount(),Integer.MAX_VALUE,
            0,0,0,0,0,0,p.allowed(),Component.translatable(p.allowed()?"screen.cargoverse.cargo_transfer.ready":"message.cargoverse.player_trade_point.reason."+p.reason()),
            CargoDataReloadListener.INSTANCE.revision(),1).withNativeFingerprint(p.fingerprint());
    }
    public Outcome commit(ServerPlayer player,ServerLevel level,CargoTransferOrderDraft draft) {
        return CargoTradeSerialExecutor.execute(level,()-> {
            var p=project(player,level,draft);
            var core=level.getBlockEntity(draft.terminalPos()) instanceof PlayerCargoTerminalBlockEntity terminal?terminal.core():null;
            boolean success=p!=null&&p.allowed()&&LivingCargoService.commit(level,player,core,p,false);
            return new Outcome(success,Component.translatable("screen.cargoverse.cargo_transfer."+(success?"ready":"failed")));
        });
    }
    public CargoTransferOrderPacket result(ServerPlayer player,ServerLevel level,CargoTransferOrderDraft draft,UUID token,CargoTransferPreview before,Component message) {
        var after=CargoInstanceRepository.get(level).findById(draft.containerId());long amount=after!=null&&after.hasCargo()?after.load().units():0;
        return new CargoTransferOrderPacket(draft.terminalPos(),token,draft.operation(),CargoTransferOrderPacket.Phase.RESULT,before.cargoGood(),before.cargoName(),
            (int)Math.abs(amount-before.containerCurrent()),before.mass(),before.containerCurrent(),before.containerMaximum(),amount-before.containerCurrent(),
            before.walletCurrent(),CurrencyService.availableValue(player,CurrencyService.DEFAULT_CURRENCY_ID)-before.walletCurrent(),before.currencyName(),before.thirdMetric(),
            before.thirdCurrent(),before.thirdDelta(),before.thirdMaximum(),0,0,0,0,0,0,false,message).withOperationStep(1);
    }
}
