package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
import cn.or15.cargoverse.trade.ItemCargoKey;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;

/** Client-synchronised instrument data for the physical cargo unloader. */
public record CargoUnloaderDisplaySnapshot(
    long containerId, String containerName, String cargoGood,
    String cargoName, int currentUnits, int maximumUnits,
    double fillRatio, double priceModifier, int totalPrice,
    String currencyName, int requestedUnits, boolean sellable,
    CargoKind kind) {
    public CargoUnloaderDisplaySnapshot(long containerId, String containerName, String cargoGood, String cargoName, int currentUnits, int maximumUnits, double fillRatio, double priceModifier, int totalPrice, String currencyName, int requestedUnits, boolean sellable) {
        this(containerId, containerName, cargoGood, cargoName, currentUnits, maximumUnits, fillRatio, priceModifier, totalPrice, currencyName, requestedUnits, sellable, CargoSelectors.kind(cargoGood));
    }
    public CargoUnloaderDisplaySnapshot withKind(CargoKind value) { return new CargoUnloaderDisplaySnapshot(containerId, containerName, cargoGood, cargoName, currentUnits, maximumUnits, fillRatio, priceModifier, totalPrice, currencyName, requestedUnits, sellable, value); }
    public static final CargoUnloaderDisplaySnapshot EMPTY =
        new CargoUnloaderDisplaySnapshot(-1L, "", ItemCargoKey.NONE.id(), "",
            0, 0, 0.0D, 1.0D, 0, "", 1, false);

    public CargoUnloaderDisplaySnapshot {
        Objects.requireNonNull(kind, "kind");
        containerName = safe(containerName);
        cargoGood = ItemCargoKey.normalize(cargoGood);
        cargoName = safe(cargoName);
        currentUnits = Math.max(0, currentUnits);
        maximumUnits = Math.max(0, maximumUnits);
        fillRatio = maximumUnits<=0 ? 0 : Math.clamp(currentUnits/(double)maximumUnits,0,1);
        priceModifier = finite(priceModifier);
        totalPrice = Math.max(0, totalPrice);
        currencyName = safe(currencyName);
        requestedUnits = Math.clamp(requestedUnits, 1, 100);
    }

    public int requestedNativeAmount() { return kind().measure().nativeAmount(requestedUnits); }
    public boolean hasContainer() { return this.containerId > 0L; }
    public boolean hasCargo() {
        return !ItemCargoKey.NONE.id().equals(this.cargoGood);
    }

    public static CargoUnloaderDisplaySnapshot empty(int requestedUnits) {
        return new CargoUnloaderDisplaySnapshot(-1L, "", ItemCargoKey.NONE.id(),
            "", 0, 0, 0.0D, 1.0D, 0, "", requestedUnits, false);
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Medium", kind.id());
        tag.putLong("ContainerId", containerId);
        tag.putString("ContainerName", containerName);
        tag.putString("ItemCargoKey", cargoGood);
        tag.putString("CargoName", cargoName);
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
            tag.getString("CargoName"), tag.getInt("CurrentUnits"),
            tag.getInt("MaximumUnits"), tag.getDouble("FillRatio"),
            tag.getDouble("PriceModifier"), tag.getInt("TotalPrice"),
            tag.getString("CurrencyName"), tag.getInt("RequestedUnits"),
            tag.getBoolean("Sellable"), tag.contains("Medium") ? CargoKind.require(tag.getString("Medium"))
                : CargoSelectors.kind(tag.getString("ItemCargoKey")));
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }
    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
