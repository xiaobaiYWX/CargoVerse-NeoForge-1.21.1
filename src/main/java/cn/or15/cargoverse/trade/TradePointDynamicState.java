package cn.or15.cargoverse.trade;

import java.util.List;

public record TradePointDynamicState(String tradePointId, int definitionSignature,
                                     int maximumListCount, double outputMultiplier,
                                     List<TradePointSaleSlot> saleSlots) {
    public TradePointDynamicState {
        tradePointId = TradePointStateSupport.safe(tradePointId);
        maximumListCount = Math.max(0, maximumListCount);
        outputMultiplier = Math.max(0.0D, outputMultiplier);
        saleSlots = saleSlots == null ? List.of() : List.copyOf(saleSlots);
    }
}
