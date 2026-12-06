package cn.or15.cargoverse.menu;

import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.trade.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/** Per-operation prices and native stock; never client authority for an actual purchase. */
public record NaturalCargoSalesRow(String key, int stock, int operationStep,
                                  int marketPrice, int currentPrice, boolean unlimited, int unlockProsperityLevel) {
    public NaturalCargoSalesRow {
        if (ResourceLocation.tryParse(key)==null || stock<0 || operationStep<1 || marketPrice<0 || currentPrice<0
            || unlockProsperityLevel<0)
            throw new IllegalArgumentException("Invalid natural sales row");
    }
    public boolean locked() { return unlockProsperityLevel>0; }
    public boolean soldOut() { return !locked() && !unlimited && stock==0; }
    public static java.util.List<NaturalCargoSalesRow> projectAll(ServerLevel level,ContainerLoaderBlockEntity terminal,java.util.List<String> keys,java.util.UUID buyer) {
        var data=CargoDataReloadListener.INSTANCE.get();
        var state=TradePointDayProcessor.recoveredState(level,terminal.tradePointId());
        var definition=TradePointDefinitionResolver.resolve(level,terminal.tradePointId());
        var sales=state.resourceCatalog().sales().stream()
            .collect(java.util.stream.Collectors.toMap(row->row.cargoGood().toString(),row->row));
        // Browsing prices depends on the buyer, never on loading-area detection.
        double signed=ManufacturerTradeService.signedBuyModifier(level,terminal.tradePointId(),buyer);
        var result=new java.util.ArrayList<NaturalCargoSalesRow>(keys.size());
        for(String key:keys) {
            int step=1000;
            if(CargoSelectors.kind(key)==CargoKind.SOLID)
                step=data.good(ResourceLocation.parse(key)).map(g->g.measure().transferStep()).orElse(1);
            else if(CargoSelectors.kind(key)==CargoKind.LIVING)step=1;
            var measure=new CargoMeasure(CargoSelectors.kind(key).unit(),step);
            var sale=sales.get(key);
            if(sale==null) {result.add(new NaturalCargoSalesRow(key,0,step,0,0,false,0));continue;}
            int unlockLevel=sale.minProsperityLevel()>state.prosperityLevel()?sale.minProsperityLevel():0;
            int stock=sale.createInventory()?measure.availableNative(state.outputCargoUnits().getOrDefault(key,0d)):0;
            int price;
            try {price=measure.priceFor(step,sale.unitPrice(),TradePointPricingService.currentBuyModifier(state,definition,key),signed);}
            catch(ArithmeticException overflow) {price=Integer.MAX_VALUE;}
            result.add(new NaturalCargoSalesRow(key,stock,step,sale.unitPrice(),price,!sale.createInventory(),unlockLevel));
        }
        return java.util.List.copyOf(result);
    }
    public void write(FriendlyByteBuf buffer) {
        buffer.writeUtf(key,256).writeVarInt(stock).writeVarInt(operationStep)
            .writeVarInt(marketPrice).writeVarInt(currentPrice).writeBoolean(unlimited).writeVarInt(unlockProsperityLevel);
    }
    public static NaturalCargoSalesRow read(FriendlyByteBuf buffer) {
        return new NaturalCargoSalesRow(buffer.readUtf(256),buffer.readVarInt(),buffer.readVarInt(),
            buffer.readVarInt(),buffer.readVarInt(),buffer.readBoolean(),buffer.readVarInt());
    }
}
