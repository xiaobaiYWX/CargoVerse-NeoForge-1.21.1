package cn.or15.cargoverse.network.dto;

/** Sale availability: finite inventory or an explicitly unlimited listing. */
public record TradePointSupplyEntry(String cargoGood, double supply, double maxSupply, boolean unlimited) {
    public TradePointSupplyEntry(String cargoGood, double supply, double maxSupply) {
        this(cargoGood, supply, maxSupply, false);
    }
}
