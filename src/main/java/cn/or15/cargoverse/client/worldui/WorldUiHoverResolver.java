package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiHitResolver;
import cn.or15.cargoverse.worldui.WorldUiResolvedHit;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.SurfaceHit;
import cn.or15.cargoverse.worldui.SurfaceTransform;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Minecraft;

import java.util.Optional;

/** Client hover helper. It predicts only highlighting; the server resolves the hit again. */
public final class WorldUiHoverResolver {
    public static Optional<WorldUiResolvedHit> resolve(
        WorldUiDefinitionRegistry definitions, WorldUiTargetSnapshot target,
        BlockHitResult hit) {
        return WorldUiHitResolver.resolve(definitions, target, hit,
            1.0D / 16.0D + 1.0E-5D);
    }

    /** Resolves the actionable region under the local player's crosshair. */
    public static Optional<WorldUiResolvedHit> resolveRay(
        WorldUiDefinitionRegistry definitions, WorldUiTargetSnapshot target,
        float partialTick, double maxDistance) {
        var player = Minecraft.getInstance().player;
        if (player == null) return Optional.empty();
        return WorldUiHitResolver.resolveRay(definitions, target,
            player.getEyePosition(partialTick), player.getViewVector(partialTick), maxDistance);
    }

    /** Instrument anchors stay in plot space for rendering; intersect them with a matching ray. */
    public static Optional<SurfaceHit> hitInstrumentSurface(SurfaceAnchor anchor, float partialTick,
                                                          double maxDistance) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return Optional.empty();
        Vec3 eye = Sable.HELPER.projectOutOfSubLevel(minecraft.level,
            minecraft.player.getEyePosition(partialTick));
        Vec3 direction = minecraft.player.getViewVector(partialTick);
        var containing = Sable.HELPER.getContaining(minecraft.level, anchor.controllerPos());
        if (!(containing instanceof ClientSubLevel vehicle)) {
            return intersectInstrument(anchor, null, eye, direction, maxDistance);
        }
        if (vehicle.isRemoved()) return Optional.empty();
        return intersectInstrument(anchor, vehicle.renderPose(partialTick), eye, direction, maxDistance);
    }

    /** Keeps canvas coordinates local and returns the hit location in world space for HUD priority. */
    public static Optional<SurfaceHit> intersectInstrument(SurfaceAnchor anchor, Pose3dc pose,
                                                          Vec3 eye, Vec3 direction, double maxDistance) {
        if (pose == null) return SurfaceTransform.rayHit(anchor, eye, direction, maxDistance);
        if (!Double.isFinite(maxDistance) || maxDistance <= 0) return Optional.empty();
        Vec3 localEye = pose.transformPositionInverse(eye);
        Vec3 localEnd = pose.transformPositionInverse(eye.add(direction.normalize().scale(maxDistance)));
        Vec3 localRay = localEnd.subtract(localEye);
        // Transform both endpoints, preserving reach even if the structure has a scale.
        if (!Double.isFinite(localRay.lengthSqr()) || localRay.lengthSqr() <= 1.0E-12D) return Optional.empty();
        return SurfaceTransform.rayHit(anchor, localEye, localRay, localRay.length())
            .map(hit -> new SurfaceHit(hit.controllerPos(), hit.surfaceId(), hit.normalizedX(), hit.normalizedY(),
                hit.canvasX(), hit.canvasY(), pose.transformPosition(hit.worldLocation())));
    }

    private WorldUiHoverResolver() {
    }
}
