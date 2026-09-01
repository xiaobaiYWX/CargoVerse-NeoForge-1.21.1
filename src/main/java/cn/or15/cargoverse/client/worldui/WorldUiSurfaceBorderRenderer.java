package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.WorldUiSurfaceKind;
import net.minecraft.resources.ResourceLocation;

/** Framework-owned inset frame shared by every display surface. */
final class WorldUiSurfaceBorderRenderer {
    static final double TILE_SIZE = 8.0D;
    private static final int WHITE = 0xFFFFFFFF;
    private static final ResourceLocation CORNER = texture("corner");
    private static final ResourceLocation SIDE = texture("side");

    static void render(WorldUiRenderContext context,
                       WorldUiSurfaceDefinition surface) {
        if (surface.kind() != WorldUiSurfaceKind.DISPLAY) return;
        double width = context.canvasWidth();
        double height = context.canvasHeight();
        double tile = Math.min(TILE_SIZE, Math.min(width / 2.0D, height / 2.0D));
        if (tile <= 0.0D) return;

        draw(context, CORNER, new SurfaceRect(0, 0, tile, tile), 0);
        draw(context, CORNER, new SurfaceRect(width - tile, 0, tile, tile), 1);
        draw(context, CORNER,
            new SurfaceRect(width - tile, height - tile, tile, tile), 2);
        draw(context, CORNER, new SurfaceRect(0, height - tile, tile, tile), 3);

        double horizontalLength = width - tile * 2.0D;
        if (horizontalLength > 0.0D) {
            draw(context, SIDE,
                new SurfaceRect(tile, 0, horizontalLength, tile), 0);
            draw(context, SIDE,
                new SurfaceRect(tile, height - tile, horizontalLength, tile), 2);
        }
        double verticalLength = height - tile * 2.0D;
        if (verticalLength > 0.0D) {
            draw(context, SIDE,
                new SurfaceRect(width - tile, tile, tile, verticalLength), 1);
            draw(context, SIDE,
                new SurfaceRect(0, tile, tile, verticalLength), 3);
        }
    }

    private static void draw(WorldUiRenderContext context,
                             ResourceLocation texture, SurfaceRect bounds,
                             int quarterTurns) {
        context.drawTextureRotated(texture, bounds, WorldUiRenderLayers.FRAME,
            WHITE, quarterTurns);
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "textures/gui/world_ui/border/" + name + ".png");
    }

    private WorldUiSurfaceBorderRenderer() {
    }
}
