package cn.or15.cargoverse.client.effect.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.world.phys.Vec3;

/** A simple translation/rotation/scale transform around an explicit model-space pivot. */
public record AnimatedPartTransform(Vec3 pivot, Vec3 translation, Vec3 rotationDegrees, Vec3 scale) {
    public static final AnimatedPartTransform IDENTITY = new AnimatedPartTransform(
        Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, new Vec3(1.0D, 1.0D, 1.0D));

    public AnimatedPartTransform {
        java.util.Objects.requireNonNull(pivot, "pivot");
        java.util.Objects.requireNonNull(translation, "translation");
        java.util.Objects.requireNonNull(rotationDegrees, "rotationDegrees");
        java.util.Objects.requireNonNull(scale, "scale");
    }

    public void apply(PoseStack poseStack) {
        poseStack.translate(translation.x, translation.y, translation.z);
        poseStack.translate(pivot.x, pivot.y, pivot.z);
        poseStack.mulPose(Axis.ZP.rotationDegrees((float) rotationDegrees.z));
        poseStack.mulPose(Axis.YP.rotationDegrees((float) rotationDegrees.y));
        poseStack.mulPose(Axis.XP.rotationDegrees((float) rotationDegrees.x));
        poseStack.scale((float) scale.x, (float) scale.y, (float) scale.z);
        poseStack.translate(-pivot.x, -pivot.y, -pivot.z);
    }

    public static AnimatedPartTransform interpolate(AnimatedPartTransform from,
                                                    AnimatedPartTransform to,
                                                    float progress) {
        double t = Math.clamp(progress, 0.0F, 1.0F);
        return new AnimatedPartTransform(
            lerp(from.pivot, to.pivot, t),
            lerp(from.translation, to.translation, t),
            lerp(from.rotationDegrees, to.rotationDegrees, t),
            lerp(from.scale, to.scale, t));
    }

    private static Vec3 lerp(Vec3 from, Vec3 to, double progress) {
        return from.add(to.subtract(from).scale(progress));
    }
}
