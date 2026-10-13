package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoContainerInstance;

/** Pure arithmetic and compatibility rules shared by loading previews and transactions. */
public final class CargoLoadingRules {
    private CargoLoadingRules() {}

    public static boolean acceptsCurrentLoad(String currentCargoGood, int currentUnits, String requestedCargoGood) {
        return currentUnits <= 0 || CargoGood.NONE.id().equals(CargoGood.normalize(currentCargoGood))
            || CargoGood.normalize(currentCargoGood).equals(CargoGood.normalize(requestedCargoGood));
    }

    /** Shared candidate filter used by every loading terminal. */
    public static boolean acceptsContainer(CargoContainerInstance container,
                                           String requestedCargoGood) {
        if (container == null) return true;
        String good = CargoGood.normalize(requestedCargoGood);
        String current = container.hasCargo()
            ? container.load().cargoGood() : CargoGood.NONE.id();
        int currentUnits = container.hasCargo() ? container.load().units() : 0;
        return container.container().supports(good)
            && acceptsCurrentLoad(current, currentUnits, good);
    }

    public static int remainingCapacity(int capacity, int currentUnits) {
        return Math.max(0, Math.max(0, capacity) - Math.max(0, currentUnits));
    }

    public static int loadAmount(int capacity, int currentUnits, double availableStock) {
        if (!Double.isFinite(availableStock) || availableStock <= 0.0D) return 0;
        int stock = availableStock >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.floor(availableStock);
        return Math.min(remainingCapacity(capacity, currentUnits), Math.max(0, stock));
    }

    public static double blendedIntegrityRatio(int currentUnits, double currentRatio, int addedUnits) {
        int safeCurrent = Math.max(0, currentUnits);
        int safeAdded = Math.max(0, addedUnits);
        if (safeCurrent + safeAdded <= 0) return 1.0D;
        double ratio = Double.isFinite(currentRatio) ? Math.max(0.0D, Math.min(1.0D, currentRatio)) : 1.0D;
        return (safeCurrent * ratio + safeAdded) / (safeCurrent + (double) safeAdded);
    }
}
