package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoContainerInstance;

/** Pure arithmetic and compatibility rules shared by loading previews and transactions. */
public final class CargoLoadingRules {
    private CargoLoadingRules() {}

    public static boolean acceptsCurrentLoad(String currentCargoGood, int currentUnits, String requestedCargoGood) {
        return currentUnits <= 0 || ItemCargoKey.NONE.id().equals(ItemCargoKey.normalize(currentCargoGood))
            || ItemCargoKey.normalize(currentCargoGood).equals(ItemCargoKey.normalize(requestedCargoGood));
    }

    /** Shared candidate filter used by every loading terminal. */
    public static boolean acceptsContainer(CargoContainerInstance container,
                                           String requestedCargoGood) {
        if (container == null) return true;
        String good = ItemCargoKey.normalize(requestedCargoGood);
        String current = container.hasCargo()
            ? container.load().cargoGood() : ItemCargoKey.NONE.id();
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

}
