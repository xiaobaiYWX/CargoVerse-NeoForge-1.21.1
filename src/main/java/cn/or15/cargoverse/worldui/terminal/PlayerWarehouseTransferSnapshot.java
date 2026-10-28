package cn.or15.cargoverse.worldui.terminal;

import net.minecraft.nbt.CompoundTag;

/** Bounded read-only management projection; not an inventory or an economic quote. */
public record PlayerWarehouseTransferSnapshot(
    String containerName, String cargoGoodId, String cargoName,
    int selectionIndex, int selectionCount, int warehouseUnits, int warehouseCapacity,
    int containerUnits, int containerCapacity, int requestedUnits,
    boolean unloading, boolean containerPresent, boolean transferAllowed, String reason, int operationStep) {
    public PlayerWarehouseTransferSnapshot(
    String containerName, String cargoGoodId, String cargoName,
    int selectionIndex, int selectionCount, int warehouseUnits, int warehouseCapacity,
    int containerUnits, int containerCapacity, int requestedUnits,
    boolean unloading, boolean containerPresent, boolean transferAllowed, String reason) {
        this(containerName, cargoGoodId, cargoName, selectionIndex, selectionCount, warehouseUnits, warehouseCapacity, containerUnits, containerCapacity, requestedUnits, unloading, containerPresent, transferAllowed, reason,cn.or15.cargoverse.cargo.content.CargoSelectors.kind(cargoGoodId).measure().transferStep());
    }
    public PlayerWarehouseTransferSnapshot withOperationStep(int step) { return new PlayerWarehouseTransferSnapshot(containerName, cargoGoodId, cargoName, selectionIndex, selectionCount, warehouseUnits, warehouseCapacity, containerUnits, containerCapacity, requestedUnits, unloading, containerPresent, transferAllowed, reason,step); }
    public static final PlayerWarehouseTransferSnapshot EMPTY = new PlayerWarehouseTransferSnapshot(
        "", "", "", 0, 0, 0, 0, 0, 0, 1, false, false, false, "not_found");

    public CompoundTag write() {
        var tag = new CompoundTag();
        tag.putInt("OperationStep",operationStep);
        tag.putString("ContainerName", containerName); tag.putString("CargoGood", cargoGoodId);
        tag.putString("CargoName", cargoName); tag.putInt("SelectionIndex", selectionIndex);
        tag.putInt("SelectionCount", selectionCount); tag.putInt("WarehouseUnits", warehouseUnits);
        tag.putInt("WarehouseCapacity", warehouseCapacity); tag.putInt("ContainerUnits", containerUnits);
        tag.putInt("ContainerCapacity", containerCapacity); tag.putInt("RequestedUnits", requestedUnits);
        tag.putBoolean("Unloading", unloading); tag.putBoolean("ContainerPresent", containerPresent);
        tag.putBoolean("TransferAllowed", transferAllowed); tag.putString("Reason", reason);
        return tag;
    }
    public static PlayerWarehouseTransferSnapshot read(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return EMPTY;
        return new PlayerWarehouseTransferSnapshot(tag.getString("ContainerName"), tag.getString("CargoGood"),
            tag.getString("CargoName"), Math.max(0, tag.getInt("SelectionIndex")), Math.max(0, tag.getInt("SelectionCount")),
            Math.max(0, tag.getInt("WarehouseUnits")), Math.max(0, tag.getInt("WarehouseCapacity")),
            Math.max(0, tag.getInt("ContainerUnits")), Math.max(0, tag.getInt("ContainerCapacity")),
            Math.clamp(tag.getInt("RequestedUnits"), 1, 100), tag.getBoolean("Unloading"),
            tag.getBoolean("ContainerPresent"), tag.getBoolean("TransferAllowed"), tag.getString("Reason"),Math.max(1,tag.getInt("OperationStep")));
    }
}
