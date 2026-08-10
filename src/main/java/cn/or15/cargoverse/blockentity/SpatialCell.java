package cn.or15.cargoverse.blockentity;

import net.minecraft.util.Mth;
import org.joml.Vector3d;

import static cn.or15.cargoverse.blockentity.CargoRailConstants.INTERFACE_INDEX_CELL_SIZE;

/** Coarse world-space cell used only for endpoint capture candidates. */
record SpatialCell(int x, int y, int z) {
    static SpatialCell of(Vector3d position) {
        return new SpatialCell(
            Mth.floor(position.x / INTERFACE_INDEX_CELL_SIZE),
            Mth.floor(position.y / INTERFACE_INDEX_CELL_SIZE),
            Mth.floor(position.z / INTERFACE_INDEX_CELL_SIZE)
        );
    }

    SpatialCell offset(int dx, int dy, int dz) {
        return new SpatialCell(this.x + dx, this.y + dy, this.z + dz);
    }
}
