package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.trade.ItemCargoKey;

/** One priced warehouse listing prepared by the server for the information cabinet. */
public record WarehouseInformationEntry(
    String cargoGood,
    double supply,
    double maxSupply,
    boolean unlimited,
    int unitPrice,
    int priceDelta,
    String currencyName
) {
    public WarehouseInformationEntry {
        cargoGood = ItemCargoKey.normalize(cargoGood);
        supply = finiteNonNegative(supply);
        maxSupply = finiteNonNegative(maxSupply);
        unitPrice = Math.max(0, unitPrice);
        currencyName = currencyName == null ? "" : currencyName.trim();
    }

    private static double finiteNonNegative(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }
}
