package cn.or15.cargoverse.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.UUID;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** The same plot bounds and interpolated transform used by both cargo overlays. */
record CargoSubLevelRenderBounds(Pose3dc pose, AABB bounds) {
    static CargoSubLevelRenderBounds find(SubLevelContainer subLevels, UUID id, float partialTick) {
        if (!(subLevels.getSubLevel(id) instanceof ClientSubLevel body) || body.isRemoved()) return null;
        var plotBounds = body.getPlot().getBoundingBox();
        var pose = body.renderPose(partialTick);
        return plotBounds == null || pose == null ? null : new CargoSubLevelRenderBounds(pose, plotBounds.toAABB());
    }

    double distanceToSqr(Vec3 worldPoint) {
        Vec3 local = pose.transformPositionInverse(worldPoint);
        Vec3 closest = new Vec3(Mth.clamp(local.x, bounds.minX, bounds.maxX),
            Mth.clamp(local.y, bounds.minY, bounds.maxY), Mth.clamp(local.z, bounds.minZ, bounds.maxZ));
        return pose.transformPosition(closest).distanceToSqr(worldPoint);
    }

    AABB relativeBounds() {
        var pivot = pose.rotationPoint();
        return bounds.move(-pivot.x(), -pivot.y(), -pivot.z());
    }

    void pushCameraRelativePose(PoseStack poseStack, Vec3 camera) {
        var position = pose.position();
        var scale = pose.scale();
        poseStack.pushPose();
        poseStack.translate(position.x() - camera.x, position.y() - camera.y, position.z() - camera.z);
        poseStack.mulPose(new Quaternionf(pose.orientation()));
        poseStack.scale((float) scale.x(), (float) scale.y(), (float) scale.z());
    }
}
