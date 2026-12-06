package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonAnimations;
import cn.or15.cargoverse.worldui.WorldUiRegion;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.button.WorldUiButtonKey;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** Framework-owned short fill pulse for successfully targeted button regions. */
final class WorldUiButtonPressRenderer {
    static void render(WorldUiRenderContext context,
                       ResourceLocation definitionId,
                       BlockPos controllerPos,
                       WorldUiSurfaceDefinition surface) {
        if (!context.interactionsVisible() || surface.regions().isEmpty()) return;
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        for (WorldUiRegion region : surface.regions()) {
            float progress = WorldUiButtonAnimations.fillProgress(
                new WorldUiButtonKey(level.dimension().location(), definitionId,
                    controllerPos, surface.id(), region.elementId()));
            if (progress <= 0.0F) continue;
            int alpha = Math.clamp(Math.round(progress * 112.0F), 0, 112);
            int color = (alpha << 24)
                | (CargoUiPalette.ACCENT & 0x00FFFFFF);
            context.fillColor(region.bounds(),
                WorldUiRenderLayers.INTERACTION, color);
        }
    }

    private WorldUiButtonPressRenderer() {
    }
}
