package cn.or15.cargoverse.trade;

/** Shared quantity clamping rules for loading/unloading previews and transactions. */
public final class CargoTransactionQuantity {
    private CargoTransactionQuantity() {}

    public static Loading loading(int requested, double stock, int remainingCapacity) {
        int stockLimited = Math.min(positive(requested), wholeUnits(stock));
        return new Loading(stockLimited, stockLimited > Math.max(0, remainingCapacity));
    }

    public static int unloading(int requested, int cargoUnits, double marketCapacity) {
        return Math.min(Math.min(positive(requested), Math.max(0, cargoUnits)), wholeUnits(marketCapacity));
    }

    public static int wholeUnits(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0;
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.floor(value);
    }

    private static int positive(int value) { return Math.max(0, value); }

    public record Loading(int effectiveUnits, boolean overloaded) {}
}
