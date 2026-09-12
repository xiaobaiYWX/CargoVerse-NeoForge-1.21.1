package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.client.screen.UiSkin;
import cn.or15.cargoverse.trademap.TradeMapFillRegion;
import cn.or15.cargoverse.trademap.TradeMapTableWorldPosition;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/** Standalone map screen coordinating terrain, marker layers and input. */
final class TradeMapScreen extends Screen {
    private static final int INK = 0xFF4B3425;
    private static final int MAP_MARGIN_X = 18;
    private static final int MAP_TOP = 28;
    private static final int MAP_BOTTOM = 22;
    private static final int MAP_ASPECT_WIDTH = 3;
    private static final int MAP_ASPECT_HEIGHT = 2;
    private static final double MIN_SCALE = 0.125D;
    private static final double MAX_SCALE = 1.0D;

    private final TradeMapClientController controller;
    private final TradeMapTileTextureCache textureCache;
    private final TradeMapMarkerLayer markerLayer = new TradeMapMarkerLayer();
    private final BlockPos sourceControllerPos;
    private double centerBlockX;
    private double centerBlockZ;
    private double sourceBlockX;
    private double sourceBlockZ;
    private double scale = 1.0D;

    TradeMapScreen(TradeMapClientController controller, BlockPos controllerPos,
                   Vec3 sourcePosition) {
        super(Component.translatable("screen.cargoverse.trade_map.title"));
        this.controller = controller;
        this.textureCache = controller.textureCache();
        this.sourceControllerPos = controllerPos.immutable();
        this.sourceBlockX = sourcePosition.x;
        this.sourceBlockZ = sourcePosition.z;
        this.centerBlockX = this.sourceBlockX;
        this.centerBlockZ = this.sourceBlockZ;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY,
                       float partialTick) {
        refreshSourcePosition();
        super.render(graphics, mouseX, mouseY, partialTick);
        TradeMapViewport viewport = viewport();
        graphics.drawCenteredString(this.font, this.title,
            (viewport.left() + viewport.right()) / 2, 14, INK);
        renderChart(graphics, mouseX, mouseY, viewport);
        renderFooter(graphics, viewport);
    }

    private void refreshSourcePosition() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        TradeMapTableWorldPosition.resolve(minecraft.level,
            this.sourceControllerPos).ifPresent(position -> {
                this.sourceBlockX = position.x;
                this.sourceBlockZ = position.z;
            });
    }

    private void renderChart(GuiGraphics graphics, int mouseX, int mouseY,
                             TradeMapViewport viewport) {
        TradeMapStore store = this.controller.store();
        int border = UiSkin.CAROVERSE_PANEL_BORDER;
        UiSkin.drawCargoVersePanel(graphics,
            viewport.left() - border, viewport.top() - border,
            viewport.right() - viewport.left() + border * 2,
            viewport.bottom() - viewport.top() + border * 2);
        graphics.fill(viewport.left(), viewport.top(),
            viewport.right(), viewport.bottom(),
            TradeMapFillMaterials.snapshot().representativeArgb(
                TradeMapFillRegion.UNEXPLORED));
        if (store == null) {
            graphics.drawCenteredString(this.font,
                Component.translatable("screen.cargoverse.trade_map.no_world"),
                (viewport.left() + viewport.right()) / 2,
                (viewport.top() + viewport.bottom()) / 2, 0xFFFFFFFF);
            return;
        }

        TradeMapVisibleMarkers visibleMarkers = this.controller.markersInside(
            viewport.minWorldX(), viewport.minWorldZ(),
            viewport.maxWorldX(), viewport.maxWorldZ());
        graphics.enableScissor(viewport.left(), viewport.top(),
            viewport.right(), viewport.bottom());
        renderTerrain(graphics, store, viewport);
        this.markerLayer.render(graphics, this.font, viewport,
            visibleMarkers, this.sourceBlockX, this.sourceBlockZ,
            mouseX, mouseY);
        graphics.disableScissor();
    }

    private void renderTerrain(GuiGraphics graphics, TradeMapStore store,
                               TradeMapViewport viewport) {
        int lod = TradeMapTileTextureCache.lodForScale(viewport.scale());
        this.textureCache.focus(viewport.anchorTileX(), viewport.anchorTileZ());
        this.textureCache.beginFrame();
        int maximumRadius = Math.max(
            Math.max(viewport.anchorTileX() - viewport.minTileX(),
                viewport.maxTileX() - viewport.anchorTileX()),
            Math.max(viewport.anchorTileZ() - viewport.minTileZ(),
                viewport.maxTileZ() - viewport.anchorTileZ()));
        for (int radius = 0; radius <= maximumRadius; radius++) {
            for (int tileZ = viewport.minTileZ();
                 tileZ <= viewport.maxTileZ(); tileZ++) {
                for (int tileX = viewport.minTileX();
                     tileX <= viewport.maxTileX(); tileX++) {
                    int tileRadius = Math.max(
                        Math.abs(tileX - viewport.anchorTileX()),
                        Math.abs(tileZ - viewport.anchorTileZ()));
                    if (tileRadius != radius) continue;
                    drawTile(graphics, store, viewport, tileX, tileZ,
                        lod, radius);
                }
            }
        }
    }

    private void drawTile(GuiGraphics graphics, TradeMapStore store,
                          TradeMapViewport viewport, int tileX, int tileZ,
                          int lod, int priority) {
        int tileScreenPixels = viewport.tileScreenPixels();
        int x0 = viewport.anchorScreenX()
            + (tileX - viewport.anchorTileX()) * tileScreenPixels;
        int y0 = viewport.anchorScreenY()
            + (tileZ - viewport.anchorTileZ()) * tileScreenPixels;
        TradeMapTileTextureCache.TextureRef texture = this.textureCache.texture(
            store, tileX, tileZ, lod, priority);
        graphics.blit(texture.location(), x0, y0,
            tileScreenPixels, tileScreenPixels, 0.0F, 0.0F,
            texture.pixelSize(), texture.pixelSize(),
            texture.pixelSize(), texture.pixelSize());
    }

    private void renderFooter(GuiGraphics graphics, TradeMapViewport viewport) {
        Component position = Component.translatable(
            "screen.cargoverse.trade_map.position",
            (int) Math.floor(this.centerBlockX),
            (int) Math.floor(this.centerBlockZ));
        Component zoom = Component.translatable(
            "screen.cargoverse.trade_map.zoom",
            String.format(Locale.ROOT, "%.2f", this.scale));
        graphics.drawString(this.font, position, viewport.left(),
            this.height - 17, INK, false);
        graphics.drawString(this.font, zoom,
            viewport.right() - this.font.width(zoom),
            this.height - 17, INK, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        TradeMapViewport viewport = viewport();
        if (viewport.contains(mouseX, mouseY)) {
            TradeMapVisibleMarkers visibleMarkers = this.controller.markersInside(
                viewport.minWorldX(), viewport.minWorldZ(),
                viewport.maxWorldX(), viewport.maxWorldZ());
            if (this.markerLayer.mouseClicked(viewport, visibleMarkers,
                mouseX, mouseY, button)) return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button,
                                double dragX, double dragY) {
        if (button == 0 && viewport().contains(mouseX, mouseY)) {
            this.centerBlockX -= dragX / this.scale;
            this.centerBlockZ -= dragY / this.scale;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,
                                 double scrollX, double scrollY) {
        TradeMapViewport viewport = viewport();
        if (!viewport.contains(mouseX, mouseY)) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        int centerScreenX = (viewport.left() + viewport.right()) / 2;
        int centerScreenY = (viewport.top() + viewport.bottom()) / 2;
        double worldX = this.centerBlockX
            + (mouseX - centerScreenX) / this.scale;
        double worldZ = this.centerBlockZ
            + (mouseY - centerScreenY) / this.scale;
        double requestedScale = Mth.clamp(
            this.scale * (scrollY > 0.0D ? 1.25D : 0.8D),
            MIN_SCALE, MAX_SCALE);
        double nextScale = snapScaleToTilePixels(requestedScale);
        this.centerBlockX = worldX - (mouseX - centerScreenX) / nextScale;
        this.centerBlockZ = worldZ - (mouseY - centerScreenY) / nextScale;
        this.scale = nextScale;
        return true;
    }

    private static int tileScreenPixels(double scale) {
        return Math.max(1,
            (int) Math.round(TradeMapTile.WORLD_BLOCKS * scale));
    }

    private static double snapScaleToTilePixels(double scale) {
        int minimumPixels = (int) Math.ceil(
            TradeMapTile.WORLD_BLOCKS * MIN_SCALE);
        int maximumPixels = (int) Math.floor(
            TradeMapTile.WORLD_BLOCKS * MAX_SCALE);
        int pixels = Mth.clamp(tileScreenPixels(scale),
            minimumPixels, maximumPixels);
        return pixels / (double) TradeMapTile.WORLD_BLOCKS;
    }

    private TradeMapViewport viewport() {
        int[] bounds = mapViewportBounds(this.width, this.height);
        return TradeMapViewport.create(bounds[0], bounds[1], bounds[2], bounds[3],
            this.centerBlockX, this.centerBlockZ, this.scale);
    }

    static int[] mapViewportBounds(int screenWidth, int screenHeight) {
        int availableWidth = Math.max(1, screenWidth - MAP_MARGIN_X * 2);
        int availableHeight = Math.max(1, screenHeight - MAP_TOP - MAP_BOTTOM);
        int units = Math.max(1, Math.min(availableWidth / MAP_ASPECT_WIDTH,
            availableHeight / MAP_ASPECT_HEIGHT));
        int mapWidth = Math.min(availableWidth, units * MAP_ASPECT_WIDTH);
        int mapHeight = Math.min(availableHeight, units * MAP_ASPECT_HEIGHT);
        int left = (screenWidth - mapWidth) / 2;
        int top = MAP_TOP + (availableHeight - mapHeight) / 2;
        return new int[] {left, top, left + mapWidth, top + mapHeight};
    }
}
