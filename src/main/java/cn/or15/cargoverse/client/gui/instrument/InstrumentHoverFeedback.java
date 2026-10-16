package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRenderLayers;
import cn.or15.cargoverse.client.worldui.WorldUiHoverResolver;
import cn.or15.cargoverse.worldui.SurfaceHit;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.action.WorldUiInteractionService;
import dev.ryanhcode.sable.Sable;
import net.minecraft.client.Minecraft;

import java.util.Optional;

/** Shared crosshair hit testing and world-space outline for packaged instruments. */
final class InstrumentHoverFeedback {
    static void render(WorldUiRenderContext context, SurfaceRect bounds,
                       InstrumentInfo info) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null
            || minecraft.screen != null || minecraft.options.hideGui) return;
        double reach = Math.sqrt(WorldUiInteractionService.DEFAULT_MAX_REACH_SQUARED)
            + WorldUiInteractionService.DEFAULT_PLANE_TOLERANCE;
        float partialTick = minecraft.getTimer().getGameTimeDeltaPartialTick(false);
        Optional<SurfaceHit> hit = WorldUiHoverResolver.hitInstrumentSurface(context.anchor(), partialTick, reach);
        if (hit.isEmpty() || !bounds.contains(
            hit.get().canvasX(), hit.get().canvasY())) return;

        drawOutline(context, bounds);
        InstrumentHoverHud.offer(info,
            Sable.HELPER.projectOutOfSubLevel(minecraft.level, minecraft.player.getEyePosition(partialTick)).distanceToSqr(
                hit.get().worldLocation()));
    }

    static double outlineThickness(SurfaceRect bounds) {
        double smallest = Math.min(bounds.width(), bounds.height());
        return Math.min(smallest * 0.5D,
            Math.max(0.25D, Math.min(1.5D, smallest * 0.08D)));
    }

    private static void drawOutline(WorldUiRenderContext context,
                                    SurfaceRect bounds) {
        double thickness = outlineThickness(bounds);
        double innerHeight = bounds.height() - thickness * 2.0D;
        context.fillColor(new SurfaceRect(bounds.x(), bounds.y(),
                bounds.width(), thickness),
            WorldUiRenderLayers.INTERACTION, CargoUiPalette.ACCENT);
        context.fillColor(new SurfaceRect(bounds.x(), bounds.bottom() - thickness,
                bounds.width(), thickness),
            WorldUiRenderLayers.INTERACTION, CargoUiPalette.ACCENT);
        if (innerHeight <= 0.0D) return;
        context.fillColor(new SurfaceRect(bounds.x(), bounds.y() + thickness,
                thickness, innerHeight),
            WorldUiRenderLayers.INTERACTION, CargoUiPalette.ACCENT);
        context.fillColor(new SurfaceRect(bounds.right() - thickness,
                bounds.y() + thickness, thickness, innerHeight),
            WorldUiRenderLayers.INTERACTION, CargoUiPalette.ACCENT);
    }

    private InstrumentHoverFeedback() {
    }
}
