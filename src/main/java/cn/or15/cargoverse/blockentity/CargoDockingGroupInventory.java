package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingConnectorTransform;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Owns the two item-backed docking group selectors and their hit geometry. */
final class CargoDockingGroupInventory {
    private static final double HIT_RADIUS_SQUARED = 0.145D * 0.145D;
    private final CargoDockingPortBlockEntity port;
    private ItemStack first = ItemStack.EMPTY;
    private ItemStack second = ItemStack.EMPTY;

    CargoDockingGroupInventory(CargoDockingPortBlockEntity port) {
        this.port = port;
    }

    String identity() {
        if (this.port.getLevel() == null) return "items:empty:empty";
        return "items:" + this.first.saveOptional(this.port.getLevel().registryAccess())
            + ":" + this.second.saveOptional(this.port.getLevel().registryAccess());
    }

    ItemStack get(boolean firstSlot) {
        return firstSlot ? this.first : this.second;
    }

    boolean set(boolean firstSlot, ItemStack stack) {
        ItemStack normalized = stack == null || stack.isEmpty()
            ? ItemStack.EMPTY : stack.copyWithCount(1);
        if (ItemStack.isSameItemSameComponents(this.get(firstSlot), normalized)) return false;
        if (firstSlot) this.first = normalized;
        else this.second = normalized;
        return true;
    }

    boolean clear() {
        if (this.first.isEmpty() && this.second.isEmpty()) return false;
        this.first = ItemStack.EMPTY;
        this.second = ItemStack.EMPTY;
        return true;
    }

    void load(ItemStack first, ItemStack second) {
        this.first = first == null ? ItemStack.EMPTY : first;
        this.second = second == null ? ItemStack.EMPTY : second;
    }

    int slotAt(Vec3 hitLocation) {
        if (hitLocation == null) return -1;
        double firstDistance = this.nearestDistanceSquared(hitLocation, true);
        double secondDistance = this.nearestDistanceSquared(hitLocation, false);
        if (firstDistance <= HIT_RADIUS_SQUARED && firstDistance <= secondDistance) return 0;
        return secondDistance <= HIT_RADIUS_SQUARED ? 1 : -1;
    }

    private double nearestDistanceSquared(Vec3 hitLocation, boolean firstSlot) {
        int side = this.nearestSide(hitLocation, firstSlot);
        return side < 0 ? Double.POSITIVE_INFINITY
            : hitLocation.distanceToSqr(this.worldPosition(firstSlot, side));
    }

    int nearestSide(Vec3 hitLocation, boolean firstSlot) {
        if (hitLocation == null) return -1;
        double nearest = Double.POSITIVE_INFINITY;
        int nearestSide = -1;
        for (int side = 0; side < CargoDockingConnectorTransform.SIDE_SLOT_FACE_COUNT; side++) {
            double distance = hitLocation.distanceToSqr(this.worldPosition(firstSlot, side));
            if (distance < nearest) {
                nearest = distance;
                nearestSide = side;
            }
        }
        return nearestSide;
    }

    Vec3 worldPosition(boolean firstSlot, int side) {
        return Vec3.atLowerCornerOf(this.port.getBlockPos()).add(this.localPosition(firstSlot, side));
    }

    Vec3 localPosition(boolean firstSlot, int side) {
        return CargoDockingConnectorTransform.transformPosition(
            this.port.getFacing(), CargoDockingConnectorTransform.canonicalSlotPosition(firstSlot, side));
    }
}
