package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.cargo.content.CargoName;
import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
import cn.or15.cargoverse.trade.ItemCargoKey;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;

/** Compact, client-synchronised projection used by the container-loader instruments. */
public record ContainerLoaderDisplaySnapshot(
    long containerId,
    String containerName,
    String loadedCargoGood,
    int currentUnits,
    int maximumUnits,
    double containerMass,
    double cargoFillRatio,
    String cargoGood,
    Component cargoName,
    String affixIdsRaw,
    double tradePointStock,
    double tradePointMaximumStock,
    double cargoUnitMass,
    int cargoTotalPrice,
    String currencyName,
    int requestedUnits,
    double requestedMass,
    boolean capacityExceeded,
    CargoKind kind, int operationStep) {
    public ContainerLoaderDisplaySnapshot(
    long containerId,
    String containerName,
    String loadedCargoGood,
    int currentUnits,
    int maximumUnits,
    double containerMass,
    double cargoFillRatio,
    String cargoGood,
    Component cargoName,
    String affixIdsRaw,
    double tradePointStock,
    double tradePointMaximumStock,
    double cargoUnitMass,
    int cargoTotalPrice,
    String currencyName,
    int requestedUnits,
    double requestedMass,
    boolean capacityExceeded,
    CargoKind kind) {
        this(containerId, containerName, loadedCargoGood, currentUnits, maximumUnits, containerMass, cargoFillRatio, cargoGood, cargoName, affixIdsRaw, tradePointStock, tradePointMaximumStock, cargoUnitMass, cargoTotalPrice, currencyName, requestedUnits, requestedMass, capacityExceeded, kind,kind.measure().transferStep());
    }
    public ContainerLoaderDisplaySnapshot(long containerId, String containerName, String loadedCargoGood, int currentUnits, int maximumUnits, double containerMass, double cargoFillRatio, String cargoGood, Component cargoName, String affixIdsRaw, double tradePointStock, double tradePointMaximumStock, double cargoUnitMass, int cargoTotalPrice, String currencyName, int requestedUnits, double requestedMass, boolean capacityExceeded) {
        this(containerId, containerName, loadedCargoGood, currentUnits, maximumUnits, containerMass, cargoFillRatio, cargoGood, cargoName, affixIdsRaw, tradePointStock, tradePointMaximumStock, cargoUnitMass, cargoTotalPrice, currencyName, requestedUnits, requestedMass, capacityExceeded, CargoSelectors.kind(cargoGood));
    }
    public ContainerLoaderDisplaySnapshot withKind(CargoKind value) { return new ContainerLoaderDisplaySnapshot(containerId, containerName, loadedCargoGood, currentUnits, maximumUnits, containerMass, cargoFillRatio, cargoGood, cargoName, affixIdsRaw, tradePointStock, tradePointMaximumStock, cargoUnitMass, cargoTotalPrice, currencyName, requestedUnits, requestedMass, capacityExceeded, value, value==kind?operationStep:value.measure().transferStep()); }
    public ContainerLoaderDisplaySnapshot withOperationStep(int step) { return new ContainerLoaderDisplaySnapshot(containerId, containerName, loadedCargoGood, currentUnits, maximumUnits, containerMass, cargoFillRatio, cargoGood, cargoName, affixIdsRaw, tradePointStock, tradePointMaximumStock, cargoUnitMass, cargoTotalPrice, currencyName, requestedUnits, requestedMass, capacityExceeded, kind,step); }
    public cn.or15.cargoverse.cargo.content.CargoMeasure measure() { return new cn.or15.cargoverse.cargo.content.CargoMeasure(kind.unit(),operationStep); }
    public static final ContainerLoaderDisplaySnapshot EMPTY =
        new ContainerLoaderDisplaySnapshot(-1L, "", ItemCargoKey.NONE.id(),
            0, 0, 0.0D, 0.0D,
            ItemCargoKey.NONE.id(), Component.empty(), "", 0.0D, 0.0D, 0.0D, 0, "",
            1, 0.0D, false);

    public ContainerLoaderDisplaySnapshot {
        Objects.requireNonNull(kind, "kind");
        if(operationStep<=0) throw new IllegalArgumentException("Invalid cargo operation step");
        containerId = Math.max(-1L, containerId);
        containerName = safe(containerName);
        loadedCargoGood = ItemCargoKey.normalize(loadedCargoGood);
        currentUnits = Math.max(0, currentUnits);
        maximumUnits = Math.max(0, maximumUnits);
        containerMass = finite(containerMass);
        cargoFillRatio = maximumUnits <= 0 ? 0 : Math.clamp(currentUnits / (double)maximumUnits, 0, 1);
        cargoGood = ItemCargoKey.normalize(cargoGood);
        Objects.requireNonNull(cargoName, "cargoName");
        affixIdsRaw = safe(affixIdsRaw);
        tradePointStock = finite(tradePointStock);
        tradePointMaximumStock = finite(tradePointMaximumStock);
        cargoUnitMass = finite(cargoUnitMass);
        cargoTotalPrice = Math.max(0, cargoTotalPrice);
        currencyName = safe(currencyName);
        requestedUnits = Math.clamp(requestedUnits, 1, 256);
        requestedMass = finite(requestedMass);
    }

    public int requestedNativeAmount() { return measure().nativeAmount(requestedUnits); }
    public boolean hasContainer() {
        return this.containerId >= 0L;
    }

    public boolean hasCargo() {
        return !ItemCargoKey.NONE.id().equals(this.cargoGood);
    }

    public boolean hasLoadedCargo() {
        return !ItemCargoKey.NONE.id().equals(this.loadedCargoGood);
    }

    public static ContainerLoaderDisplaySnapshot emptyWithRequestedUnits(
        int requestedUnits) {
        return new ContainerLoaderDisplaySnapshot(-1L, "", ItemCargoKey.NONE.id(),
            0, 0, 0.0D, 0.0D,
            ItemCargoKey.NONE.id(), Component.empty(), "", 0.0D, 0.0D, 0.0D, 0, "",
            requestedUnits, 0.0D, false);
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Medium", kind.id());
        tag.putInt("OperationStep",operationStep);
        tag.putLong("ContainerId", this.containerId);
        tag.putString("ContainerName", this.containerName);
        tag.putString("LoadedCargoGood", this.loadedCargoGood);
        tag.putInt("CurrentUnits", this.currentUnits);
        tag.putInt("MaximumUnits", this.maximumUnits);
        tag.putDouble("ContainerMass", this.containerMass);
        tag.putDouble("CargoFillRatio", this.cargoFillRatio);
        tag.putString("ItemCargoKey", this.cargoGood);
        tag.putString("CargoNameComponent", CargoName.encode(this.cargoName));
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
        return new ContainerLoaderDisplaySnapshot(
            tag.getLong("ContainerId"), tag.getString("ContainerName"),
            tag.getString("LoadedCargoGood"),
            tag.getInt("CurrentUnits"), tag.getInt("MaximumUnits"),
            tag.getDouble("ContainerMass"), tag.getDouble("CargoFillRatio"),
            tag.getString("ItemCargoKey"), CargoName.decode(tag.getString("CargoNameComponent")),
            tag.getString("AffixIds"), tag.getDouble("TradePointStock"),
            tag.getDouble("TradePointMaximumStock"),
            tag.getDouble("CargoUnitMass"),
            tag.getInt("CargoTotalPrice"), tag.getString("CurrencyName"),
            tag.getInt("RequestedUnits"), tag.getDouble("RequestedMass"),
            tag.getBoolean("CapacityExceeded"), CargoKind.require(tag.getString("Medium")),Math.max(1,tag.getInt("OperationStep")));
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
