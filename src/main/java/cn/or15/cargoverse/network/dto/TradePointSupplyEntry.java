package cn.or15.cargoverse.network.dto;

/** Network value for one input or output inventory meter. */
public record TradePointSupplyEntry(String cargoType, double supply, double maxSupply) {}
