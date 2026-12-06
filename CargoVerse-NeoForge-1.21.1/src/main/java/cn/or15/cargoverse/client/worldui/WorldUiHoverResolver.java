package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiResolvedHit;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.SurfaceHit;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Minecraft;

import java.util.Optional;

/** Client hover helper. It predicts only highlighting; the server resolves the hit again. */
public final class WorldUiHoverResolver {
    private static WorldUiHoverCache frame;
    private static WorldUiHoverCache storage;
    private static boolean initialized;
    private static float framePartialTick;

    public static void beginFrame(float partialTick) {
        if (storage != null) storage.clear();
        frame = null;
        initialized = false;
        framePartialTick = partialTick;
    }

    public static void clear() { frame = storage = null; initialized = false; }

    private static WorldUiHoverCache frame() {
        if (!initialized) {
            initialized = true;
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level != null && minecraft.player != null && minecraft.screen == null && !minecraft.options.hideGui) {
                Vec3 eye = Sable.HELPER.projectOutOfSubLevel(minecraft.level, minecraft.player.getEyePosition(framePartialTick));
                Vec3 direction = minecraft.player.getViewVector(framePartialTick);
                if (storage == null) storage = new WorldUiHoverCache(eye, direction, WorldUiHoverResolver::space);
                else storage.reset(eye, direction);
                frame = storage;
            }
        }
        return frame;
    }

    private static WorldUiHoverCache.Space space(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        if (level == null) return WorldUiHoverCache.Space.REMOVED;
        var containing = Sable.HELPER.getContaining(level, pos);
        if (containing instanceof ClientSubLevel vehicle) return vehicle.isRemoved() ? WorldUiHoverCache.Space.REMOVED
            : new WorldUiHoverCache.Space(vehicle.renderPose(framePartialTick), false);
        return WorldUiHoverCache.Space.WORLD;
    }

    public static boolean canHover() { return frame() != null; }

    public static double distanceSquared(SurfaceHit hit) {
        var current = frame();
        return current == null ? Double.POSITIVE_INFINITY : current.eye().distanceToSqr(hit.worldLocation());
    }

    /** Resolves the actionable region under the local player's crosshair. */
    public static Optional<WorldUiResolvedHit> resolveRay(
        WorldUiDefinitionRegistry definitions, WorldUiTargetSnapshot target,
        double maxDistance) {
        if (disabledFacility(target.controllerPos())) return Optional.empty();
        var current = frame();
        if (current == null) return Optional.empty();
        var definition = definitions.get(target.definitionId()).orElse(null);
        if (definition == null) return Optional.empty();
        WorldUiResolvedHit nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (var anchor : target.surfaces()) {
            var surface = definition.surface(anchor.surfaceId()).orElse(null);
            if (surface == null || surface.regions().isEmpty() || surface.canvasWidth() != anchor.canvasWidth()
                || surface.canvasHeight() != anchor.canvasHeight()) continue;
            var hit = current.hit(anchor, maxDistance).orElse(null);
            if (hit == null) continue;
            var region = surface.hit(hit.canvasX(), hit.canvasY()).orElse(null);
            if (region == null) continue;
            double distance = current.eye().distanceToSqr(hit.worldLocation());
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = new WorldUiResolvedHit(definition, surface, region, hit);
            }
        }
        return Optional.ofNullable(nearest);
    }

    /** Instrument anchors stay in plot space for rendering; intersect them with a matching ray. */
    public static Optional<SurfaceHit> hitSurface(SurfaceAnchor anchor, double maxDistance) {
        if (disabledFacility(anchor.controllerPos())) return Optional.empty();
        var current = frame();
        return current == null ? Optional.empty() : current.hit(anchor, maxDistance);
    }

    private WorldUiHoverResolver() {
    }

    private static boolean disabledFacility(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        return level != null
            && cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess
                .isFacility(level.getBlockState(pos))
            && !cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess.isStatic(level, pos);
    }
}
