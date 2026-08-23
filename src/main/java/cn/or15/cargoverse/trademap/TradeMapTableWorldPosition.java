package cn.or15.cargoverse.trademap;

import cn.or15.cargoverse.blockentity.TradeMapTableBlockEntity;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** Resolves a chart table's local block position into the parent world's map space. */
public final class TradeMapTableWorldPosition {
    /**
     * Sable keeps blocks belonging to a physical structure in shipyard coordinates.
     * Its projection helper is also the identity transform for ordinary world blocks,
     * so every chart-table consumer can use this single conversion path.
     */
    public static Vec3 project(Level level, Vec3 localPosition) {
        return Sable.HELPER.projectOutOfSubLevel(level, localPosition);
    }

    /** Resolves and projects the center of a valid 2x2 through 5x5 table. */
    public static Optional<Vec3> resolve(Level level, BlockPos controllerPos) {
        if (level.getBlockEntity(controllerPos)
            instanceof TradeMapTableBlockEntity table) {
            return table.resolveStructure()
                .map(structure -> project(level, structure.center()));
        }
        return Optional.empty();
    }

    private TradeMapTableWorldPosition() {
    }
}
