package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoNumbers;

/** Shared quantity clamping rules for loading/unloading previews and transactions. */
public final class CargoTransactionQuantity {
    private CargoTransactionQuantity() {}

    public static Loading loading(int requested, double stock, int remainingCapacity) {
        int stockLimited = Math.min(positive(requested), wholeUnits(stock));
        int remaining = Math.max(0, remainingCapacity);
        boolean overloaded = stockLimited > remaining;
        return new Loading(Math.min(stockLimited, remaining), overloaded);
    }

    public static int unloading(int requested, int cargoUnits) {
        return Math.min(positive(requested), Math.max(0, cargoUnits));
    }

    public static int wholeUnits(double value) {
        return CargoNumbers.wholeNonNegativeInt(value);
    }

    private static int positive(int value) { return Math.max(0, value); }

    public record Loading(int effectiveUnits, boolean overloaded) {}
}
