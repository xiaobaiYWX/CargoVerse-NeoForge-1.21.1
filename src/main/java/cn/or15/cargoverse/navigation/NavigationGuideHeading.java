package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.block.NavigationGuideBlock;
import cn.or15.cargoverse.blockentity.NavigationGuideBlockEntity;
import dev.ryanhcode.sable.Sable;
import net.minecraft.world.phys.Vec3;

/** Physical-structure adapter. The math itself stays in NavigationSteering for isolated tests. */
public final class NavigationGuideHeading {
    public static double error(NavigationGuideBlockEntity guide, NavigationTarget target) {
        // Idle guides do not look up a sub-level or allocate pose/vector transforms.
        if (target == null) return 0;
        Vec3 center = Vec3.atCenterOf(guide.getBlockPos());
        var front = guide.getBlockState().getValue(NavigationGuideBlock.HORIZONTAL_FACING);
        var subLevel = Sable.HELPER.getContaining(guide);
        var pose = subLevel == null ? null : subLevel.logicalPose();
        Vec3 worldCenter = pose == null ? center : pose.transformPosition(center);
        Vec3 localFront = new Vec3(front.getStepX(), 0, front.getStepZ());
        // Handbook destinations already use world coordinates. Never project the target again.
        Vec3 delta = Vec3.atCenterOf(target.position()).subtract(worldCenter);
        return pose == null ? NavigationSteering.headingError(localFront, delta)
            : NavigationSteering.headingError(localFront, delta, pose.orientation());
    }

    private NavigationGuideHeading() {}
}
