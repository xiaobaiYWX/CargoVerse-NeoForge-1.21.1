package cn.or15.cargoverse.client.trademap;

import net.minecraft.world.phys.Vec3;

/** The player artwork points north (up). Screen-positive rotation is clockwise. */
final class TradeMapPlayerHeading {
    static float degrees(Vec3 worldLook, float previous) {
        if (!Double.isFinite(worldLook.x) || !Double.isFinite(worldLook.z)
            || worldLook.horizontalDistanceSqr() < 1.0e-8D) return previous;
        return (float) Math.toDegrees(Math.atan2(worldLook.x, -worldLook.z));
    }

    private TradeMapPlayerHeading() {}
}
