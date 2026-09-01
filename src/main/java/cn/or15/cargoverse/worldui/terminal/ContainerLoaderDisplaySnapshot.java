package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.trade.CargoGood;
import net.minecraft.nbt.CompoundTag;

/** Compact, client-synchronised projection used by the container-loader instruments. */
public record ContainerLoaderDisplaySnapshot(
    long containerId,
    String containerName,
    String loadedCargoGood,
    int currentUnits,
    int maximumUnits,
    double containerMass,
    double durabilityRatio,
    String cargoGood,
    String cargoName,
    String affixIdsRaw,
    double tradePointStock,
    double tradePointMaximumStock,
    double cargoUnitMass,
    int cargoTotalPrice,
    String currencyName,
    int requestedUnits,
    double requestedMass,
    boolean capacityExceeded
) {
    public static final ContainerLoaderDisplaySnapshot EMPTY =
        new ContainerLoaderDisplaySnapshot(-1L, "", CargoGood.NONE.id(),
            0, 0, 0.0D, 0.0D,
            CargoGood.NONE.id(), "", "", 0.0D, 0.0D, 0.0D, 0, "",
            1, 0.0D, false);

    public ContainerLoaderDisplaySnapshot {
        containerId = Math.max(-1L, containerId);
        containerName = safe(containerName);
        loadedCargoGood = CargoGood.normalize(loadedCargoGood);
        currentUnits = Math.max(0, currentUnits);
        maximumUnits = Math.max(0, maximumUnits);
        containerMass = finite(containerMass);
        durabilityRatio = Math.clamp(finite(durabilityRatio), 0.0D, 1.0D);
        cargoGood = CargoGood.normalize(cargoGood);
        cargoName = safe(cargoName);
        affixIdsRaw = safe(affixIdsRaw);
        tradePointStock = finite(tradePointStock);
        tradePointMaximumStock = finite(tradePointMaximumStock);
        cargoUnitMass = finite(cargoUnitMass);
        cargoTotalPrice = Math.max(0, cargoTotalPrice);
        currencyName = safe(currencyName);
        requestedUnits = Math.clamp(requestedUnits, 1, 100);
        requestedMass = finite(requestedMass);
    }

    public boolean hasContainer() {
        return this.containerId >= 0L;
    }

    public boolean hasCargo() {
        return !CargoGood.NONE.id().equals(this.cargoGood);
    }

    public boolean hasLoadedCargo() {
        return !CargoGood.NONE.id().equals(this.loadedCargoGood);
    }

    public static ContainerLoaderDisplaySnapshot emptyWithRequestedUnits(
        int requestedUnits) {
        return new ContainerLoaderDisplaySnapshot(-1L, "", CargoGood.NONE.id(),
            0, 0, 0.0D, 0.0D,
            CargoGood.NONE.id(), "", "", 0.0D, 0.0D, 0.0D, 0, "",
            requestedUnits, 0.0D, false);
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("ContainerId", this.containerId);
        tag.putString("ContainerName", this.containerName);
        tag.putString("LoadedCargoGood", this.loadedCargoGood);
        tag.putInt("CurrentUnits", this.currentUnits);
        tag.putInt("MaximumUnits", this.maximumUnits);
        tag.putDouble("ContainerMass", this.containerMass);
        tag.putDouble("DurabilityRatio", this.durabilityRatio);
        tag.putString("CargoGood", this.cargoGood);
        tag.putString("CargoName", this.cargoName);
        tag.putString("AffixIds", this.affixIdsRaw);
        tag.putDouble("TradePointStock", this.tradePointStock);
        tag.putDouble("TradePointMaximumStock", this.tradePointMaximumStock);
        tag.putDouble("CargoUnitMass", this.cargoUnitMass);
        tag.putInt("CargoTotalPrice", this.cargoTotalPrice);
        tag.putString("CurrencyName", this.currencyName);
        tag.putInt("RequestedUnits", this.requestedUnits);
        tag.putDouble("RequestedMass", this.requestedMass);
        tag.putBoolean("CapacityExceeded", this.capacityExceeded);
        return tag;
    }

    public static ContainerLoaderDisplaySnapshot read(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return EMPTY;
        // CargoMass was used by the first display snapshot version. Keep it as
        // a migration fallback until the next server refresh supplies unit mass.
        double cargoUnitMass = tag.contains("CargoUnitMass")
            ? tag.getDouble("CargoUnitMass") : tag.getDouble("CargoMass");
        return new ContainerLoaderDisplaySnapshot(
            tag.getLong("ContainerId"), tag.getString("ContainerName"),
            tag.getString("LoadedCargoGood"),
            tag.getInt("CurrentUnits"), tag.getInt("MaximumUnits"),
            tag.getDouble("ContainerMass"), tag.getDouble("DurabilityRatio"),
            tag.getString("CargoGood"), tag.getString("CargoName"),
            tag.getString("AffixIds"), tag.getDouble("TradePointStock"),
            tag.getDouble("TradePointMaximumStock"), cargoUnitMass,
            tag.getInt("CargoTotalPrice"), tag.getString("CurrencyName"),
            tag.getInt("RequestedUnits"), tag.getDouble("RequestedMass"),
            tag.getBoolean("CapacityExceeded"));
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
