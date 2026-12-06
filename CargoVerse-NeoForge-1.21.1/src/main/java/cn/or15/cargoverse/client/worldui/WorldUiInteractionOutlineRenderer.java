package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.WorldUiResolvedHit;
import cn.or15.cargoverse.worldui.button.WorldUiButtonRegistry;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderRegistry;
import net.minecraft.resources.ResourceLocation;

/** Framework-owned hover outline for every actionable World UI region. */
final class WorldUiInteractionOutlineRenderer {
    static void render(WorldUiRenderContext context, WorldUiResolvedHit hovered,
                       ResourceLocation definitionId) {
        if (hovered == null || !context.surfaceId().equals(hovered.surface().id())) return;
        SurfaceRect bounds = hovered.region().bounds();
        var button = WorldUiButtonRegistry.GLOBAL.get(
                new WorldUiButtonRegistry.Key(definitionId,
                    hovered.surface().id(), hovered.region().elementId()));
        var slider = WorldUiSliderRegistry.GLOBAL.get(
            new WorldUiSliderRegistry.Key(definitionId,
                hovered.surface().id()));
        double thickness = button.map(spec -> spec.hoverOutlineThickness())
            .orElseGet(() -> slider
                .map(spec -> spec.hoverOutlineThickness())
                .orElseGet(() -> Math.min(0.25D,
                    Math.min(bounds.width(), bounds.height()) * 0.5D)));
        double outward = button.map(spec -> spec.hoverOutlineOutward())
            .orElseGet(() -> slider
                .map(spec -> spec.hoverOutlineOutward())
                .orElse(WorldUiRenderLayers.INTERACTION));
        context.fillColor(
            new SurfaceRect(bounds.x(), bounds.y(), bounds.width(), thickness),
            outward, CargoUiPalette.ACCENT);
        context.fillColor(
            new SurfaceRect(bounds.x(), bounds.bottom() - thickness,
                bounds.width(), thickness), outward,
            CargoUiPalette.ACCENT);
        double innerHeight = Math.max(0.0D, bounds.height() - thickness * 2.0D);
        if (innerHeight <= 0.0D) return;
        context.fillColor(
            new SurfaceRect(bounds.x(), bounds.y() + thickness,
                thickness, innerHeight), outward,
            CargoUiPalette.ACCENT);
        context.fillColor(
            new SurfaceRect(bounds.right() - thickness, bounds.y() + thickness,
                thickness, innerHeight), outward,
            CargoUiPalette.ACCENT);
    }

    private WorldUiInteractionOutlineRenderer() {
    }
}
