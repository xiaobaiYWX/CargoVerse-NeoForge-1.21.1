package cn.or15.cargoverse.cargo;

import net.minecraft.nbt.CompoundTag;

/** Pure, deterministic load state transitions shared by both cargo terminals. */
public final class CargoLoadMutation {
    private CargoLoadMutation() {}

    public static CargoLoad append(CargoLoad previous, CargoGoodSnapshot good,
                                   int addedUnits, double integrityRatio,
                                   CompoundTag affixState, String currencyId,
                                   int transactionPrice, long gameTime) {
        CargoLoad before = previous == null ? CargoLoad.EMPTY : previous;
        int added = Math.max(0, addedUnits);
        if (added <= 0 || good == null || good.isEmpty()) return before;
        int totalUnits = saturatedAdd(before.isEmpty() ? 0 : before.units(), added);
        double ratio = Double.isFinite(integrityRatio)
            ? Math.max(0.0D, Math.min(1.0D, integrityRatio)) : 0.0D;
        return new CargoLoad(good, totalUnits, good.baseIntegrity() * ratio,
            affixState, currencyId,
            saturatedAdd(before.isEmpty() ? 0 : before.acquisitionCost(), transactionPrice),
            before.isEmpty() ? Math.max(0L, gameTime) : before.loadedGameTime(),
            "active", "", 0L);
    }

    public static CargoLoad remove(CargoLoad loaded, int removedUnits) {
        if (loaded == null || loaded.isEmpty() || removedUnits <= 0) return loaded == null ? CargoLoad.EMPTY : loaded;
        int remainingUnits = Math.max(0, loaded.units() - removedUnits);
        if (remainingUnits <= 0) return CargoLoad.EMPTY;
        return new CargoLoad(loaded.good(), remainingUnits, loaded.integrity(),
            loaded.affixState(), loaded.settlementCurrencyId(),
            proportionalRemainingCost(loaded.acquisitionCost(), loaded.units(), remainingUnits),
            loaded.loadedGameTime(), loaded.status(), loaded.invalidReason(),
            loaded.statusSinceEpochMillis());
    }

    static int proportionalRemainingCost(int totalCost, int totalUnits,
                                         int remainingUnits) {
        if (totalCost <= 0 || totalUnits <= 0 || remainingUnits <= 0) return 0;
        double value = totalCost * (remainingUnits / (double) totalUnits);
        return !Double.isFinite(value) || value <= 0.0D ? 0
            : value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.round(value);
    }

    private static int saturatedAdd(int a, int b) {
        long value = (long) Math.max(0, a) + Math.max(0, b);
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
    }
}
