package cn.or15.cargoverse.locator;

import net.minecraft.world.phys.AABB;

/** A client-visible cargo operation volume, independent of its owning block. */
public interface CargoOperationArea {
    CargoLocatorType locatorType();
    AABB areaBounds();
}
