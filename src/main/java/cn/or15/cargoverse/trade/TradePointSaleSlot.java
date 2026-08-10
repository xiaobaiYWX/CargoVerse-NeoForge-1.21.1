package cn.or15.cargoverse.trade;

public record TradePointSaleSlot(String cargoDefinitionId, String cargoType,
                                 int requiredProsperity, boolean alwaysAvailable) {
    public TradePointSaleSlot {
        cargoDefinitionId = TradePointStateSupport.safe(cargoDefinitionId);
        cargoType = CargoType.normalize(cargoType);
        requiredProsperity = Math.max(0, requiredProsperity);
    }
}
