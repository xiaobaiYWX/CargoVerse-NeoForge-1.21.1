package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.worldui.WorldUiResolvedHit;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** Owns the fixed render order around terminal-specific canvas content. */
final class WorldUiSurfaceDecorationRenderer {
    static void beforeContent(WorldUiRenderContext context,
                              WorldUiSurfaceDefinition surface) {
        WorldUiSurfaceBackgroundRenderer.render(context, surface);
    }

    static void afterContent(WorldUiRenderContext context,
                             WorldUiSurfaceDefinition surface,
                             WorldUiResolvedHit hovered,
                             ResourceLocation definitionId,
                             BlockPos controllerPos) {
        WorldUiSurfaceBorderRenderer.render(context, surface);
        WorldUiButtonPressRenderer.render(context, definitionId,
            controllerPos, surface);
        WorldUiInteractionOutlineRenderer.render(context, hovered,
            definitionId);
    }

    private WorldUiSurfaceDecorationRenderer() {
    }
}
