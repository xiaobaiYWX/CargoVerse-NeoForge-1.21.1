package cn.or15.cargoverse.cargo.content;

/** Native integer amounts and UI/quote steps are distinct; conversion is O(1), never per-unit iteration. */
public record CargoMeasure(String nativeUnit, int transferStep) {
    /** Native per-item mass and fallback. Group-based trades use items(actualMaximumStackSize). */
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
    public String operationQuantity(long nativeAmount) {
        if(nativeAmount<0) throw new IllegalArgumentException("Negative cargo amount");
        var value=java.math.BigDecimal.valueOf(nativeAmount).divide(java.math.BigDecimal.valueOf(transferStep),6,java.math.RoundingMode.HALF_UP).stripTrailingZeros();
        return value.toPlainString()+" "+(nativeUnit.equals("pcs")?"stack":operationUnit());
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
        return Math.min(requested, Math.min(available, space));
    }
    public static CargoMeasure items(int stackSize) { return new CargoMeasure("pcs", stackSize); }
    public double operations(int nativeAmount) { requireNonnegative(nativeAmount); return nativeAmount / (double) transferStep; }
    /** Stock is configured in operation units, but only whole native objects can be moved. */
    public int availableNative(double operations) {
        if (Double.isNaN(operations) || operations < 0) throw new IllegalArgumentException("Invalid stock");
        if (operations >= Integer.MAX_VALUE / (double) transferStep) return Integer.MAX_VALUE;
        // Stored fractions originate in integer native amounts; recover the same quantum after double storage.
        return (int)Math.round(operations * transferStep);
    }
    public double subtractNative(double storedOperations,int nativeAmount) {
        requireNonnegative(nativeAmount);
        if(!Double.isFinite(storedOperations) || storedOperations<0) throw new IllegalArgumentException("Invalid stock");
        var remaining=java.math.BigDecimal.valueOf(storedOperations).multiply(java.math.BigDecimal.valueOf(transferStep))
            .setScale(0,java.math.RoundingMode.HALF_UP).subtract(java.math.BigDecimal.valueOf(nativeAmount));
        if(remaining.signum()<0) throw new IllegalArgumentException("Stock exhausted");
        double result=remaining.divide(java.math.BigDecimal.valueOf(transferStep),java.math.MathContext.DECIMAL128).doubleValue();
        if(nativeAmount>0 && result>=storedOperations) throw new ArithmeticException("Native stock precision exceeded");
        return result;
    }
    /** Round once, after the complete transaction and all modifiers, never per remainder or item. */
    public int priceFor(int nativeAmount, int pricePerStep, double... modifiers) {
        requireNonnegative(nativeAmount); requireNonnegative(pricePerStep);
        var numerator = java.math.BigDecimal.valueOf(pricePerStep).multiply(java.math.BigDecimal.valueOf(nativeAmount));
        for (double modifier : modifiers) {
            if (!Double.isFinite(modifier) || modifier < 0) throw new IllegalArgumentException("Invalid price modifier");
            numerator = numerator.multiply(java.math.BigDecimal.valueOf(modifier));
        }
        return numerator.divide(java.math.BigDecimal.valueOf(transferStep), 0, java.math.RoundingMode.CEILING).intValueExact();
    }
    /** Complete cargo mass, including remainders, rounded upward to one decimal place. */
    public double massFor(int nativeAmount, double massPerStep) {
        requireNonnegative(nativeAmount);
        if (!Double.isFinite(massPerStep) || massPerStep < 0)
            throw new IllegalArgumentException("Invalid cargo mass");
        double mass=java.math.BigDecimal.valueOf(massPerStep).multiply(java.math.BigDecimal.valueOf(nativeAmount))
            .divide(java.math.BigDecimal.valueOf(transferStep), 1, java.math.RoundingMode.CEILING).doubleValue();
        if(!Double.isFinite(mass)) throw new IllegalArgumentException("Cargo mass overflow");
        return mass;
    }
    private static void requireNonnegative(int value) {
        if (value < 0) throw new IllegalArgumentException("Negative cargo amount");
    }
}
