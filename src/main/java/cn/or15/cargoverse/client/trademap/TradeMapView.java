package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapWorldPosition;
import cn.or15.cargoverse.trademap.TradeMapFillRegion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Reusable player-state map canvas; each host supplies its own destination interaction. */
public final class TradeMapView {
    private static final double MIN_SCALE = 0.125D;
    private static final double MAX_SCALE = 1.0D;

    private final TradeMapClientController controller;
    private final TradeMapTileTextureCache textureCache;
    private final TradeMapMarkerLayer markerLayer;
    private final Supplier<TradeMapSelectableMarker.Reference> destination;
    private double centerBlockX;
    private double centerBlockZ;
    private double sourceBlockX;
    private double sourceBlockZ;
    private float sourceHeading;
    private int left;
    private int top;
    private int right;
    private int bottom;
    private Font font;
    private boolean dragging;
    private double scale = 1.0D;

    TradeMapView(TradeMapClientController controller, Vec3 sourcePosition) {
        this(controller, sourcePosition, controller::navigateTo, controller::navigationReference);
    }

    TradeMapView(TradeMapClientController controller, Vec3 sourcePosition,
                 Consumer<TradeMapSelectableMarker> navigateTo,
                 Supplier<TradeMapSelectableMarker.Reference> destination) {
        this.controller = controller;
        this.markerLayer = new TradeMapMarkerLayer(controller::marker,
            this::centerOnMarker, navigateTo, destination);
        this.destination = destination;
        this.textureCache = controller.textureCache();
        this.sourceBlockX = sourcePosition.x;
        this.sourceBlockZ = sourcePosition.z;
        this.centerBlockX = this.sourceBlockX;
        this.centerBlockZ = this.sourceBlockZ;
    }

    public void setBounds(int left, int top, int width, int height) {
        this.left = left;
        this.top = top;
        this.right = left + width;
        this.bottom = top + height;
    }

    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        this.font = font;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.player != null) {
            Vec3 position = TradeMapWorldPosition.project(
                minecraft.level, minecraft.player.position());
            this.sourceBlockX = position.x;
            this.sourceBlockZ = position.z;
            // Sable rotates calculateViewVector into world space. Zero local pitch keeps map heading
            // stable when looking straight down/up; do not apply the vehicle rotation a second time.
            float partialTick = minecraft.getTimer().getGameTimeDeltaPartialTick(false);
            this.sourceHeading = TradeMapPlayerHeading.degrees(
                minecraft.player.calculateViewVector(0.0F, minecraft.player.getViewYRot(partialTick)), sourceHeading);
        }
        TradeMapViewport viewport = viewport();
        renderChart(graphics, mouseX, mouseY, viewport);
    }

    private void renderChart(GuiGraphics graphics, int mouseX, int mouseY,
                             TradeMapViewport viewport) {
        TradeMapStore store = this.controller.store();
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
        try {
            renderTerrain(graphics, store, viewport);
            this.markerLayer.render(graphics, this.font, viewport,
                visibleMarkers, this.sourceBlockX, this.sourceBlockZ, this.sourceHeading,
                mouseX, mouseY);
        } finally {
            graphics.disableScissor();
        }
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

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        TradeMapViewport viewport = viewport();
        if (viewport.contains(mouseX, mouseY)) {
            TradeMapVisibleMarkers visibleMarkers = this.controller.markersInside(
                viewport.minWorldX(), viewport.minWorldZ(),
                viewport.maxWorldX(), viewport.maxWorldZ());
            boolean consumed = this.markerLayer.mouseClicked(viewport, visibleMarkers,
                mouseX, mouseY, button);
            this.dragging = button == 0 && !consumed;
            return true;
        }
        this.markerLayer.cancelPendingClick();
        return false;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button,
                                double dragX, double dragY) {
        if (this.dragging && button == 0 && viewport().contains(mouseX, mouseY)) {
            this.markerLayer.cancelPendingClick();
            this.centerBlockX -= dragX / this.scale;
            this.centerBlockZ -= dragY / this.scale;
            return true;
        }
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY,
                                 double scrollX, double scrollY) {
        TradeMapViewport viewport = viewport();
        if (scrollY == 0.0D || !viewport.contains(mouseX, mouseY)) {
            return false;
        }
        this.markerLayer.cancelPendingClick();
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

    public void stopDragging() {
        this.dragging = false;
    }

    /** Opens the known trade point's card without changing the navigation destination. */
    public boolean focusTradePoint(String instanceId) {
        if (instanceId == null || instanceId.isBlank()) return false;
        var marker = this.controller.marker(new TradeMapSelectableMarker.Reference(
            TradeMapSelectableMarker.Kind.TRADE_POINT, instanceId));
        return focusMarker(marker);
    }

    /** Focus the personal destination, including structures and non-broadcast marker records. */
    public boolean focusNavigationDestination() {
        return focusMarker(controller.marker(destination.get()));
    }

    /** Coordinate snapshots remain usable even when their marker is no longer in the catalogue. */
    public void centerOnPosition(BlockPos position) {
        centerBlockX = position.getX();
        centerBlockZ = position.getZ();
        stopDragging();
    }

    private boolean focusMarker(TradeMapSelectableMarker marker) {
        if (marker == null) return false;
        centerOnMarker(marker);
        this.markerLayer.select(marker);
        return true;
    }

    private void centerOnMarker(TradeMapSelectableMarker marker) {
        this.centerBlockX = marker.position().getX();
        this.centerBlockZ = marker.position().getZ();
        stopDragging();
    }

    private TradeMapViewport viewport() {
        return TradeMapViewport.create(this.left, this.top, this.right,
            this.bottom, this.centerBlockX, this.centerBlockZ, this.scale);
    }
}
