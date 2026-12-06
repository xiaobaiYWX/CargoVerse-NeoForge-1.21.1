package cn.or15.cargoverse.trademap;

import dev.ryanhcode.sable.Sable;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Converts ordinary or shipyard-local positions into the trade map's world space. */
public final class TradeMapWorldPosition {
    /**
     * Sable's projection is an identity transform for ordinary world blocks
     * and projects physical-structure coordinates back into their parent world.
     */
    public static Vec3 project(Level level, Vec3 localPosition) {
        return Sable.HELPER.projectOutOfSubLevel(level, localPosition);
    }

    private TradeMapWorldPosition() {
    }
}
