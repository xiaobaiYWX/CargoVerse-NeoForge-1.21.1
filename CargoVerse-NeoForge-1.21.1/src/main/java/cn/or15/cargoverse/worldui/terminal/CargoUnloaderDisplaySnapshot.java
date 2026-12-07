package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.cargo.content.CargoName;
import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
import cn.or15.cargoverse.trade.ItemCargoKey;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;

/** Client-synchronised instrument data for the physical cargo unloader. */
public record CargoUnloaderDisplaySnapshot(
    long containerId, String containerName, String cargoGood,
    Component cargoName, int currentUnits, int maximumUnits,
    double fillRatio, double priceModifier, int totalPrice,
    String currencyName, int requestedUnits, boolean sellable,
    CargoKind kind, int operationStep) {
    public CargoUnloaderDisplaySnapshot(
    long containerId, String containerName, String cargoGood,
    Component cargoName, int currentUnits, int maximumUnits,
    double fillRatio, double priceModifier, int totalPrice,
    String currencyName, int requestedUnits, boolean sellable,
    CargoKind kind) {
        this(containerId, containerName, cargoGood, cargoName, currentUnits, maximumUnits, fillRatio, priceModifier, totalPrice, currencyName, requestedUnits, sellable, kind,kind.measure().transferStep());
    }
    public CargoUnloaderDisplaySnapshot(long containerId, String containerName, String cargoGood, Component cargoName, int currentUnits, int maximumUnits, double fillRatio, double priceModifier, int totalPrice, String currencyName, int requestedUnits, boolean sellable) {
        this(containerId, containerName, cargoGood, cargoName, currentUnits, maximumUnits, fillRatio, priceModifier, totalPrice, currencyName, requestedUnits, sellable, CargoSelectors.kind(cargoGood));
    }
    public CargoUnloaderDisplaySnapshot withKind(CargoKind value) { return new CargoUnloaderDisplaySnapshot(containerId, containerName, cargoGood, cargoName, currentUnits, maximumUnits, fillRatio, priceModifier, totalPrice, currencyName, requestedUnits, sellable, value, value==kind?operationStep:value.measure().transferStep()); }
    public CargoUnloaderDisplaySnapshot withOperationStep(int step) { return new CargoUnloaderDisplaySnapshot(containerId, containerName, cargoGood, cargoName, currentUnits, maximumUnits, fillRatio, priceModifier, totalPrice, currencyName, requestedUnits, sellable, kind,step); }
    public cn.or15.cargoverse.cargo.content.CargoMeasure measure() { return new cn.or15.cargoverse.cargo.content.CargoMeasure(kind.unit(),operationStep); }
    public static final CargoUnloaderDisplaySnapshot EMPTY =
        new CargoUnloaderDisplaySnapshot(-1L, "", ItemCargoKey.NONE.id(), Component.empty(),
            0, 0, 0.0D, 1.0D, 0, "", 1, false);

    public CargoUnloaderDisplaySnapshot {
        Objects.requireNonNull(kind, "kind");
        if(operationStep<=0) throw new IllegalArgumentException("Invalid cargo operation step");
        containerName = safe(containerName);
        cargoGood = ItemCargoKey.normalize(cargoGood);
        Objects.requireNonNull(cargoName, "cargoName");
        currentUnits = Math.max(0, currentUnits);
        maximumUnits = Math.max(0, maximumUnits);
        fillRatio = maximumUnits<=0 ? 0 : Math.clamp(currentUnits/(double)maximumUnits,0,1);
        priceModifier = finite(priceModifier);
        totalPrice = Math.max(0, totalPrice);
        currencyName = safe(currencyName);
        requestedUnits = Math.clamp(requestedUnits, 1, 256);
    }

    public int requestedNativeAmount() { return measure().nativeAmount(requestedUnits); }
    public boolean hasContainer() { return this.containerId > 0L; }
    public boolean hasCargo() {
        return !ItemCargoKey.NONE.id().equals(this.cargoGood);
    }

    public static CargoUnloaderDisplaySnapshot empty(int requestedUnits) {
        return new CargoUnloaderDisplaySnapshot(-1L, "", ItemCargoKey.NONE.id(),
            Component.empty(), 0, 0, 0.0D, 1.0D, 0, "", requestedUnits, false);
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Medium", kind.id());
        tag.putInt("OperationStep",operationStep);
        tag.putLong("ContainerId", containerId);
        tag.putString("ContainerName", containerName);
        tag.putString("ItemCargoKey", cargoGood);
        tag.putString("CargoNameComponent", CargoName.encode(cargoName));
        tag.putInt("CurrentUnits", currentUnits);
        tag.putInt("MaximumUnits", maximumUnits);
        tag.putDouble("FillRatio", fillRatio);
        tag.putDouble("PriceModifier", priceModifier);
        tag.putInt("TotalPrice", totalPrice);
        tag.putString("CurrencyName", currencyName);
        tag.putInt("RequestedUnits", requestedUnits);
        tag.putBoolean("Sellable", sellable);
        return tag;
    }

    public static CargoUnloaderDisplaySnapshot read(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return EMPTY;
        return new CargoUnloaderDisplaySnapshot(tag.getLong("ContainerId"),
            tag.getString("ContainerName"), tag.getString("ItemCargoKey"),
            CargoName.decode(tag.getString("CargoNameComponent")), tag.getInt("CurrentUnits"),
            tag.getInt("MaximumUnits"), tag.getDouble("FillRatio"),
            tag.getDouble("PriceModifier"), tag.getInt("TotalPrice"),
            tag.getString("CurrencyName"), tag.getInt("RequestedUnits"),
            tag.getBoolean("Sellable"), CargoKind.require(tag.getString("Medium")),Math.max(1,tag.getInt("OperationStep")));
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }
    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
