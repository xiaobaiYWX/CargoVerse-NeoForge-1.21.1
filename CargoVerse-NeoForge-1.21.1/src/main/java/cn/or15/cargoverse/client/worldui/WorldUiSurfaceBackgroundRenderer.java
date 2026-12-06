package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.WorldUiSurfaceKind;

/** Framework-owned solid fill shared by every display surface. */
final class WorldUiSurfaceBackgroundRenderer {
    static void render(WorldUiRenderContext context,
                       WorldUiSurfaceDefinition surface) {
        if (surface.kind() != WorldUiSurfaceKind.DISPLAY) return;
        context.fillCanvas(
            WorldUiRenderLayers.BACKGROUND, CargoUiPalette.PANEL_BACKGROUND);
    }

    private WorldUiSurfaceBackgroundRenderer() {
    }
}
