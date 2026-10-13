package cn.or15.cargoverse.worldui.terminal;

import net.minecraft.nbt.CompoundTag;

/** Server-authored state shown by the owner warehouse transfer terminal. */
public record PlayerWarehouseTransferSnapshot(
    String containerName,
    String cargoGoodId,
    int selectionIndex,
    int selectionCount,
    int warehouseUnits,
    int warehouseCapacity,
    double warehouseIntegrity,
    int containerUnits,
    int containerCapacity,
    double containerIntegrity,
    int saleReserveUnits,
    int purchaseTargetUnits,
    int requestedUnits,
    boolean unloading,
    boolean containerPresent,
    boolean transferAllowed,
    String reason
) {
    public static final PlayerWarehouseTransferSnapshot EMPTY = new
        PlayerWarehouseTransferSnapshot("", "", 0, 0, 0, 0, 1.0D, 0, 0,
            1.0D, 0, 0, 1, false, false, false, "not_found");

    public PlayerWarehouseTransferSnapshot {
        containerName = containerName == null ? "" : containerName;
        cargoGoodId = cargoGoodId == null ? "" : cargoGoodId;
        selectionIndex = Math.max(0, selectionIndex);
        selectionCount = Math.max(0, selectionCount);
        warehouseUnits = Math.max(0, warehouseUnits);
        warehouseCapacity = Math.max(0, warehouseCapacity);
        warehouseIntegrity = normalize(warehouseIntegrity);
        containerUnits = Math.max(0, containerUnits);
        containerCapacity = Math.max(0, containerCapacity);
        containerIntegrity = normalize(containerIntegrity);
        saleReserveUnits = Math.max(0, saleReserveUnits);
        purchaseTargetUnits = Math.max(0, purchaseTargetUnits);
        requestedUnits = Math.max(1, requestedUnits);
        reason = reason == null ? "" : reason;
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putString("ContainerName", containerName);
        tag.putString("CargoGood", cargoGoodId);
        tag.putInt("SelectionIndex", selectionIndex);
        tag.putInt("SelectionCount", selectionCount);
        tag.putInt("WarehouseUnits", warehouseUnits);
        tag.putInt("WarehouseCapacity", warehouseCapacity);
        tag.putDouble("WarehouseIntegrity", warehouseIntegrity);
        tag.putInt("ContainerUnits", containerUnits);
        tag.putInt("ContainerCapacity", containerCapacity);
        tag.putDouble("ContainerIntegrity", containerIntegrity);
        tag.putInt("SaleReserveUnits", saleReserveUnits);
        tag.putInt("PurchaseTargetUnits", purchaseTargetUnits);
        tag.putInt("RequestedUnits", requestedUnits);
        tag.putBoolean("Unloading", unloading);
        tag.putBoolean("ContainerPresent", containerPresent);
        tag.putBoolean("TransferAllowed", transferAllowed);
        tag.putString("Reason", reason);
        return tag;
    }

    public static PlayerWarehouseTransferSnapshot read(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return EMPTY;
        return new PlayerWarehouseTransferSnapshot(tag.getString(
            "ContainerName"), tag.getString("CargoGood"),
            tag.getInt("SelectionIndex"), tag.getInt("SelectionCount"),
            tag.getInt("WarehouseUnits"), tag.getInt("WarehouseCapacity"),
            tag.getDouble("WarehouseIntegrity"),
            tag.getInt("ContainerUnits"), tag.getInt("ContainerCapacity"),
            tag.getDouble("ContainerIntegrity"),
            tag.getInt("SaleReserveUnits"),
            tag.getInt("PurchaseTargetUnits"),
            Math.max(1, tag.getInt("RequestedUnits")),
            tag.getBoolean("Unloading"), tag.getBoolean("ContainerPresent"),
            tag.getBoolean("TransferAllowed"), tag.getString("Reason"));
    }

    private static double normalize(double value) {
        return Double.isFinite(value) ? Math.clamp(value, 0.0D, 1.0D)
            : 1.0D;
    }
}
