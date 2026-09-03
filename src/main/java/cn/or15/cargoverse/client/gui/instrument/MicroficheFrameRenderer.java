package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Owns the authored tiles, mirroring and pixel tiling of the microfiche frame. */
final class MicroficheFrameRenderer {
    static final int CORNER_WIDTH = 14;
    static final int CORNER_HEIGHT = 16;
    static final int SIDE_WIDTH = 10;
    static final int SIDE_TILE_HEIGHT = 10;
    static final int EDGE_TILE_WIDTH = 20;
    static final int EDGE_HEIGHT = 6;
    static final int MIN_WIDTH = CORNER_WIDTH * 2;
    static final int MIN_HEIGHT = CORNER_HEIGHT * 2;

    private static final ResourceLocation CORNER = texture("corner");
    private static final ResourceLocation SIDE = texture("side");
    private static final ResourceLocation TOP_EDGE = texture("top_edge");

    private MicroficheFrameRenderer() {
    }

    static FrameLayout layout(SurfaceRect bounds) {
        Objects.requireNonNull(bounds, "bounds");
        requireFinite(bounds);
        if (bounds.width() < MIN_WIDTH || bounds.height() < MIN_HEIGHT) {
            throw new IllegalArgumentException("Microfiche reader requires at least "
                + MIN_WIDTH + "x" + MIN_HEIGHT + " pixels");
        }
        SurfaceRect content = new SurfaceRect(
            bounds.x() + SIDE_WIDTH,
            bounds.y() + EDGE_HEIGHT,
            bounds.width() - SIDE_WIDTH * 2.0D,
            bounds.height() - EDGE_HEIGHT * 2.0D);
        return new FrameLayout(bounds, content,
            horizontalTiles(bounds), verticalTiles(bounds));
    }

    static void drawGui(GuiGraphics graphics, FrameLayout layout) {
        Objects.requireNonNull(graphics, "graphics");
        SurfaceRect bounds = layout.bounds();
        drawGuiPiece(graphics, CORNER,
            new SurfaceRect(bounds.x(), bounds.y(), CORNER_WIDTH, CORNER_HEIGHT),
            CORNER_WIDTH, CORNER_HEIGHT, false, false);
        drawGuiPiece(graphics, CORNER,
            new SurfaceRect(bounds.right() - CORNER_WIDTH, bounds.y(),
                CORNER_WIDTH, CORNER_HEIGHT),
            CORNER_WIDTH, CORNER_HEIGHT, true, false);
        drawGuiPiece(graphics, CORNER,
            new SurfaceRect(bounds.x(), bounds.bottom() - CORNER_HEIGHT,
                CORNER_WIDTH, CORNER_HEIGHT),
            CORNER_WIDTH, CORNER_HEIGHT, false, true);
        drawGuiPiece(graphics, CORNER,
            new SurfaceRect(bounds.right() - CORNER_WIDTH,
                bounds.bottom() - CORNER_HEIGHT,
                CORNER_WIDTH, CORNER_HEIGHT),
            CORNER_WIDTH, CORNER_HEIGHT, true, true);
        for (SurfaceRect tile : layout.horizontalTiles()) {
            drawGuiPiece(graphics, TOP_EDGE, tile,
                (int) Math.ceil(tile.width()), EDGE_HEIGHT, false, false);
            drawGuiPiece(graphics, TOP_EDGE,
                new SurfaceRect(tile.x(), bounds.bottom() - EDGE_HEIGHT,
                    tile.width(), EDGE_HEIGHT),
                (int) Math.ceil(tile.width()), EDGE_HEIGHT, false, true);
        }
        for (SurfaceRect tile : layout.verticalTiles()) {
            drawGuiPiece(graphics, SIDE, tile,
                SIDE_WIDTH, (int) Math.ceil(tile.height()), false, false);
            drawGuiPiece(graphics, SIDE,
                new SurfaceRect(bounds.right() - SIDE_WIDTH, tile.y(),
                    SIDE_WIDTH, tile.height()),
                SIDE_WIDTH, (int) Math.ceil(tile.height()), true, false);
        }
    }

    static void drawWorld(WorldUiRenderContext context, FrameLayout layout,
                          double outward) {
        Objects.requireNonNull(context, "context");
        SurfaceRect bounds = layout.bounds();
        drawWorldPiece(context, CORNER,
            new SurfaceRect(bounds.x(), bounds.y(), CORNER_WIDTH, CORNER_HEIGHT),
            outward, 1.0F, 1.0F, false, false);
        drawWorldPiece(context, CORNER,
            new SurfaceRect(bounds.right() - CORNER_WIDTH, bounds.y(),
                CORNER_WIDTH, CORNER_HEIGHT),
            outward, 1.0F, 1.0F, true, false);
        drawWorldPiece(context, CORNER,
            new SurfaceRect(bounds.x(), bounds.bottom() - CORNER_HEIGHT,
                CORNER_WIDTH, CORNER_HEIGHT),
            outward, 1.0F, 1.0F, false, true);
        drawWorldPiece(context, CORNER,
            new SurfaceRect(bounds.right() - CORNER_WIDTH,
                bounds.bottom() - CORNER_HEIGHT,
                CORNER_WIDTH, CORNER_HEIGHT),
            outward, 1.0F, 1.0F, true, true);
        for (SurfaceRect tile : layout.horizontalTiles()) {
            float u = (float) (tile.width() / EDGE_TILE_WIDTH);
            drawWorldPiece(context, TOP_EDGE, tile, outward,
                u, 1.0F, false, false);
            drawWorldPiece(context, TOP_EDGE,
                new SurfaceRect(tile.x(), bounds.bottom() - EDGE_HEIGHT,
                    tile.width(), EDGE_HEIGHT),
                outward, u, 1.0F, false, true);
        }
        for (SurfaceRect tile : layout.verticalTiles()) {
            float v = (float) (tile.height() / SIDE_TILE_HEIGHT);
            drawWorldPiece(context, SIDE, tile, outward,
                1.0F, v, false, false);
            drawWorldPiece(context, SIDE,
                new SurfaceRect(bounds.right() - SIDE_WIDTH, tile.y(),
                    SIDE_WIDTH, tile.height()),
                outward, 1.0F, v, true, false);
        }
    }

    private static List<SurfaceRect> horizontalTiles(SurfaceRect bounds) {
        return tiles(bounds.x() + CORNER_WIDTH,
            bounds.right() - CORNER_WIDTH, EDGE_TILE_WIDTH,
            start -> new SurfaceRect(start, bounds.y(),
                Math.min(EDGE_TILE_WIDTH,
                    bounds.right() - CORNER_WIDTH - start), EDGE_HEIGHT));
    }

    private static List<SurfaceRect> verticalTiles(SurfaceRect bounds) {
        return tiles(bounds.y() + CORNER_HEIGHT,
            bounds.bottom() - CORNER_HEIGHT, SIDE_TILE_HEIGHT,
            start -> new SurfaceRect(bounds.x(), start, SIDE_WIDTH,
                Math.min(SIDE_TILE_HEIGHT,
                    bounds.bottom() - CORNER_HEIGHT - start)));
    }

    private static List<SurfaceRect> tiles(double start, double end,
                                           double tileSize,
                                           TileFactory factory) {
        List<SurfaceRect> result = new ArrayList<>();
        for (double cursor = start; cursor < end; cursor += tileSize) {
            result.add(factory.create(cursor));
        }
        return List.copyOf(result);
    }

    private static void drawGuiPiece(GuiGraphics graphics,
                                     ResourceLocation texture,
                                     SurfaceRect bounds,
                                     int sourceWidth, int sourceHeight,
                                     boolean flipX, boolean flipY) {
        int left = round(bounds.x());
        int top = round(bounds.y());
        int right = round(bounds.right());
        int bottom = round(bounds.bottom());
        if (right <= left || bottom <= top) return;
        graphics.pose().pushPose();
        if (flipX) {
            graphics.pose().translate(left + right, 0.0D, 0.0D);
            graphics.pose().scale(-1.0F, 1.0F, 1.0F);
        }
        if (flipY) {
            graphics.pose().translate(0.0D, top + bottom, 0.0D);
            graphics.pose().scale(1.0F, -1.0F, 1.0F);
        }
        graphics.blit(texture, left, top, right - left, bottom - top,
            0.0F, 0.0F, sourceWidth, sourceHeight,
            textureWidth(texture), textureHeight(texture));
        graphics.pose().popPose();
    }

    private static void drawWorldPiece(WorldUiRenderContext context,
                                       ResourceLocation texture,
                                       SurfaceRect bounds, double outward,
                                       float uExtent, float vExtent,
                                       boolean flipX, boolean flipY) {
        context.drawTextureRegion(texture, bounds, outward, 0xFFFFFFFF,
            flipX ? uExtent : 0.0F,
            flipY ? vExtent : 0.0F,
            flipX ? 0.0F : uExtent,
            flipY ? 0.0F : vExtent);
    }

    private static int textureWidth(ResourceLocation texture) {
        return texture.equals(CORNER) ? CORNER_WIDTH
            : texture.equals(SIDE) ? SIDE_WIDTH : EDGE_TILE_WIDTH;
    }

    private static int textureHeight(ResourceLocation texture) {
        return texture.equals(CORNER) ? CORNER_HEIGHT
            : texture.equals(SIDE) ? SIDE_TILE_HEIGHT : EDGE_HEIGHT;
    }

    private static int round(double value) {
        return (int) Math.round(value);
    }

    private static void requireFinite(SurfaceRect bounds) {
        if (!Double.isFinite(bounds.x()) || !Double.isFinite(bounds.y())
            || !Double.isFinite(bounds.width())
            || !Double.isFinite(bounds.height())) {
            throw new IllegalArgumentException(
                "Microfiche reader bounds must be finite");
        }
    }

    private static ResourceLocation texture(String name) {
        return InstrumentTextures.resolve("microfiche_reader", name);
    }

    record FrameLayout(SurfaceRect bounds, SurfaceRect contentBounds,
                       List<SurfaceRect> horizontalTiles,
                       List<SurfaceRect> verticalTiles) {
        FrameLayout {
            horizontalTiles = List.copyOf(horizontalTiles);
            verticalTiles = List.copyOf(verticalTiles);
        }
    }

    @FunctionalInterface
    private interface TileFactory {
        SurfaceRect create(double start);
    }
}
