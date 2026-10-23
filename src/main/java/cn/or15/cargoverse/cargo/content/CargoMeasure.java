package cn.or15.cargoverse.cargo.content;

/** Native integer amounts and UI/quote steps are distinct; conversion is O(1), never per-unit iteration. */
public record CargoMeasure(String nativeUnit, int transferStep) {
    public static final CargoMeasure ITEMS = new CargoMeasure("pcs", 1);
    public static final CargoMeasure LIQUID = new CargoMeasure("mB", 1000);
    public static final CargoMeasure ENTITIES = new CargoMeasure("mob", 1);

    public CargoMeasure {
        if (nativeUnit == null || nativeUnit.isBlank() || transferStep <= 0)
            throw new IllegalArgumentException("Invalid cargo measurement");
    }
    public int nativeAmount(int operationUnits) {
        requireNonnegative(operationUnits);
        return Math.multiplyExact(operationUnits, transferStep);
    }
    /** Label for one quoted/selected operation, distinct from a native amount's unit. */
    public String operationUnit() {
        return transferStep == 1 ? nativeUnit : transferStep + nativeUnit;
    }
    public int wholeUnits(int nativeAmount) {
        requireNonnegative(nativeAmount);
        return nativeAmount / transferStep;
    }
    public int remainder(int nativeAmount) {
        requireNonnegative(nativeAmount);
        return nativeAmount % transferStep;
    }
    public int transferableAmount(int requestedUnits, int available, int space) {
        requireNonnegative(available); requireNonnegative(space);
        int requested = nativeAmount(requestedUnits);
        return nativeAmount(wholeUnits(Math.min(requested, Math.min(available, space))));
    }
    /** Uses the entire native amount, including the remainder; final physics rounding is separate. */
    public double massFor(int nativeAmount, double massPerStep) {
        requireNonnegative(nativeAmount);
        if (!Double.isFinite(massPerStep) || massPerStep < 0)
            throw new IllegalArgumentException("Invalid cargo mass");
        double mass = nativeAmount / (double)transferStep * massPerStep;
        if (!Double.isFinite(mass)) throw new IllegalArgumentException("Cargo mass overflow");
        return mass;
    }
    private static void requireNonnegative(int value) {
        if (value < 0) throw new IllegalArgumentException("Negative cargo amount");
    }
}
