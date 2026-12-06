package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.trade.ManufacturerTradeService;
import cn.or15.cargoverse.trade.TradePointAcquisitionLimit;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointDefinitionResolver;
import cn.or15.cargoverse.trade.TradePointPricingService;
import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.cargo.content.CargoMeasure;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Read-only acquisition quotations, with remaining quota in native cargo units. */
public record NaturalCargoAcquisitionRow(String key, int remaining, int operationStep,
                                         int marketPrice, int acquisitionPrice, boolean unlimited, int unlockProsperityLevel) {
    public NaturalCargoAcquisitionRow {
        if (ResourceLocation.tryParse(key)==null || remaining<0 || operationStep<1
            || marketPrice<0 || acquisitionPrice<0 || unlockProsperityLevel<0) throw new IllegalArgumentException("Invalid acquisition row");
    }
    public boolean locked() { return unlockProsperityLevel>0; }
    public boolean soldOut() { return !locked() && !unlimited && remaining==0; }

    public static List<NaturalCargoAcquisitionRow> projectAll(ServerLevel level,String point,UUID seller) {
        var data=CargoDataReloadListener.INSTANCE.get();
        var state=TradePointDayProcessor.recoveredState(level,point);
        var definition=TradePointDefinitionResolver.resolve(level,point);
        double signed=ManufacturerTradeService.signedSellModifier(level,point,seller);
        var result=new ArrayList<NaturalCargoAcquisitionRow>();
        for(var entry:state.resourceCatalog().acquisitions().stream()
            .sorted(Comparator.comparing(row->row.cargoGood().toString())).toList()) {
            String key=entry.cargoGood().toString();
            var kind=CargoSelectors.kind(key);
            int step=kind==CargoKind.SOLID?data.good(entry.cargoGood()).map(g->g.measure().transferStep()).orElse(1)
                :kind.isFluid()?1000:1;
            var measure=new CargoMeasure(kind.unit(),step);
            int remaining=entry.dailyLimitEnabled()?TradePointAcquisitionLimit.remainingNative(state,entry,measure):0;
            int price;
            try { price=measure.priceFor(step,entry.unitPrice(),TradePointPricingService.currentSellModifier(state,definition,key),signed); }
            catch(ArithmeticException overflow) { price=Integer.MAX_VALUE; }
            int unlockLevel=entry.minProsperityLevel()>state.prosperityLevel()?entry.minProsperityLevel():0;
            result.add(new NaturalCargoAcquisitionRow(key,remaining,step,entry.unitPrice(),price,!entry.dailyLimitEnabled(),unlockLevel));
        }
        result.sort(Comparator.comparingInt(NaturalCargoAcquisitionRow::unlockProsperityLevel));
        return List.copyOf(result);
    }
    public void write(FriendlyByteBuf buffer) {
        buffer.writeUtf(key,256).writeVarInt(remaining).writeVarInt(operationStep)
            .writeVarInt(marketPrice).writeVarInt(acquisitionPrice).writeBoolean(unlimited).writeVarInt(unlockProsperityLevel);
    }
    public static NaturalCargoAcquisitionRow read(FriendlyByteBuf buffer) {
        return new NaturalCargoAcquisitionRow(buffer.readUtf(256),buffer.readVarInt(),buffer.readVarInt(),
            buffer.readVarInt(),buffer.readVarInt(),buffer.readBoolean(),buffer.readVarInt());
    }
}
