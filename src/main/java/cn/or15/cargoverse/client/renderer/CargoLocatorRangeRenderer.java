package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.CargoLocatorBlockEntity;
import cn.or15.cargoverse.locator.CargoLocatorType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Proximity-visible operation-volume surfaces for cargo transfer points. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class CargoLocatorRangeRenderer {
    static final double VISIBILITY_DISTANCE = 24.0D;
    private static final int SCAN_CHUNK_RADIUS = 8;
    private static final long SCAN_INTERVAL_TICKS = 10L;
    private static final float ANIMATION_DURATION_SECONDS = 0.20F;
    private static final double SURFACE_OFFSET = 0.002D;
    private static final int SURFACE_ALPHA = 28;
    /** Neutral mask; replace this path when the authored white texture arrives. */
    private static final ResourceLocation SURFACE_TEXTURE =
        ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    private static ClientLevel cachedLevel;
    private static List<CargoLocatorBlockEntity> cachedPoints = List.of();
    private static long lastScanTick = Long.MIN_VALUE;
    private static int lastScanChunkX = Integer.MIN_VALUE;
    private static int lastScanChunkZ = Integer.MIN_VALUE;
    private static final Map<BlockPos, VisibilityAnimation> animations =
        new HashMap<>();
    private static long lastFrameNanos;

    private CargoLocatorRangeRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage()
            != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;

        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) {
            clearCache();
            return;
        }

        refreshCache(level, minecraft.player.blockPosition());
        float frameSeconds = frameSeconds();
        Vec3 viewer = minecraft.player.position();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers()
            .bufferSource();
        RenderType surfacesType = RenderType.entityTranslucent(SURFACE_TEXTURE);
        List<VisibleRange> visibleRanges = new ArrayList<>();

        for (CargoLocatorBlockEntity point : cachedPoints) {
            if (point.isRemoved() || point.getLevel() != level) continue;
            AABB bounds = point.areaBounds();
            boolean targetVisible = isVisible(point.locatorType(), bounds,
                viewer);
            BlockPos key = point.getBlockPos().immutable();
            VisibilityAnimation animation = animations.get(key);
            if (animation == null) {
                if (!targetVisible) continue;
                animation = new VisibilityAnimation();
                animations.put(key, animation);
            }
            float scale = animation.advance(targetVisible, frameSeconds);
            if (scale <= 0.001F) {
                if (!targetVisible) animations.remove(key);
                continue;
            }
            Color color = colorFor(point.locatorType());
            AABB relative = scaleFromCenter(bounds, scale)
                .move(-camera.x, -camera.y, -camera.z)
                .inflate(SURFACE_OFFSET);
            visibleRanges.add(new VisibleRange(relative, color));
        }

        if (visibleRanges.isEmpty()) return;

        VertexConsumer surfaces = buffers.getBuffer(surfacesType);
        for (VisibleRange range : visibleRanges) {
            renderSurfaces(poseStack, surfaces, range.bounds(), range.color());
        }
        buffers.endBatch(surfacesType);

        RenderType linesType = RenderType.lines();
        VertexConsumer lines = buffers.getBuffer(linesType);
        for (VisibleRange range : visibleRanges) {
            Color color = range.color();
            LevelRenderer.renderLineBox(poseStack, lines, range.bounds(),
                color.red(), color.green(), color.blue(), 0.95F);
        }
        buffers.endBatch(linesType);
    }

    static boolean isVisible(CargoLocatorType type, AABB bounds,
                             Vec3 viewerPosition) {
        return type != CargoLocatorType.SPAWN
            && bounds.distanceToSqr(viewerPosition)
            <= VISIBILITY_DISTANCE * VISIBILITY_DISTANCE;
    }

    static Color colorFor(CargoLocatorType type) {
        return switch (type) {
            case LOADING -> new Color(1.00F, 0.55F, 0.20F);
            case UNLOADING -> new Color(0.25F, 0.78F, 1.00F);
            case SPAWN -> new Color(1.00F, 1.00F, 1.00F);
        };
    }

    static AABB scaleFromCenter(AABB bounds, float scale) {
        double clamped = Math.clamp(scale, 0.0F, 1.0F);
        Vec3 center = bounds.getCenter();
        return new AABB(
            center.x + (bounds.minX - center.x) * clamped,
            center.y + (bounds.minY - center.y) * clamped,
            center.z + (bounds.minZ - center.z) * clamped,
            center.x + (bounds.maxX - center.x) * clamped,
            center.y + (bounds.maxY - center.y) * clamped,
            center.z + (bounds.maxZ - center.z) * clamped);
    }

    static float easedScale(float progress) {
        float clamped = Math.clamp(progress, 0.0F, 1.0F);
        return clamped * clamped * (3.0F - 2.0F * clamped);
    }

    private static void refreshCache(ClientLevel level, BlockPos viewerPos) {
        int chunkX = viewerPos.getX() >> 4;
        int chunkZ = viewerPos.getZ() >> 4;
        long gameTime = level.getGameTime();
        boolean stale = cachedLevel != level
            || chunkX != lastScanChunkX || chunkZ != lastScanChunkZ
            || gameTime < lastScanTick
            || gameTime - lastScanTick >= SCAN_INTERVAL_TICKS;
        if (!stale) return;

        if (cachedLevel != level) {
            animations.clear();
            lastFrameNanos = 0L;
        }

        List<CargoLocatorBlockEntity> points = new ArrayList<>();
        Set<BlockPos> pointPositions = new HashSet<>();
        for (int x = chunkX - SCAN_CHUNK_RADIUS;
             x <= chunkX + SCAN_CHUNK_RADIUS; x++) {
            for (int z = chunkZ - SCAN_CHUNK_RADIUS;
                 z <= chunkZ + SCAN_CHUNK_RADIUS; z++) {
                LevelChunk chunk = level.getChunkSource().getChunk(x, z,
                    ChunkStatus.FULL, false);
                if (chunk == null) continue;
                chunk.getBlockEntities().values().forEach(blockEntity -> {
                    if (blockEntity instanceof CargoLocatorBlockEntity point) {
                        points.add(point);
                        pointPositions.add(point.getBlockPos().immutable());
                    }
                });
            }
        }
        cachedLevel = level;
        cachedPoints = List.copyOf(points);
        animations.keySet().retainAll(pointPositions);
        lastScanTick = gameTime;
        lastScanChunkX = chunkX;
        lastScanChunkZ = chunkZ;
    }

    private static void clearCache() {
        cachedLevel = null;
        cachedPoints = List.of();
        animations.clear();
        lastFrameNanos = 0L;
        lastScanTick = Long.MIN_VALUE;
        lastScanChunkX = Integer.MIN_VALUE;
        lastScanChunkZ = Integer.MIN_VALUE;
    }

    private static float frameSeconds() {
        long now = System.nanoTime();
        if (lastFrameNanos == 0L) {
            lastFrameNanos = now;
            return 1.0F / 60.0F;
        }
        float elapsed = (now - lastFrameNanos) / 1_000_000_000.0F;
        lastFrameNanos = now;
        return Math.clamp(elapsed, 0.0F, 0.05F);
    }

    private static void renderSurfaces(PoseStack poseStack,
                                       VertexConsumer consumer, AABB box,
                                       Color color) {
        PoseStack.Pose pose = poseStack.last();
        quad(consumer, pose,
            vertex(box.minX, box.minY, box.maxZ, 0, 1),
            vertex(box.minX, box.maxY, box.maxZ, 0, 0),
            vertex(box.minX, box.maxY, box.minZ, 1, 0),
            vertex(box.minX, box.minY, box.minZ, 1, 1), color, -1, 0, 0);
        quad(consumer, pose,
            vertex(box.maxX, box.minY, box.minZ, 0, 1),
            vertex(box.maxX, box.maxY, box.minZ, 0, 0),
            vertex(box.maxX, box.maxY, box.maxZ, 1, 0),
            vertex(box.maxX, box.minY, box.maxZ, 1, 1), color, 1, 0, 0);
        quad(consumer, pose,
            vertex(box.minX, box.minY, box.minZ, 0, 1),
            vertex(box.minX, box.maxY, box.minZ, 0, 0),
            vertex(box.maxX, box.maxY, box.minZ, 1, 0),
            vertex(box.maxX, box.minY, box.minZ, 1, 1), color, 0, 0, -1);
        quad(consumer, pose,
            vertex(box.maxX, box.minY, box.maxZ, 0, 1),
            vertex(box.maxX, box.maxY, box.maxZ, 0, 0),
            vertex(box.minX, box.maxY, box.maxZ, 1, 0),
            vertex(box.minX, box.minY, box.maxZ, 1, 1), color, 0, 0, 1);
    }

    private static Vertex vertex(double x, double y, double z,
                                 float u, float v) {
        return new Vertex((float)x, (float)y, (float)z, u, v);
    }

    private static void quad(VertexConsumer consumer, PoseStack.Pose pose,
                             Vertex a, Vertex b, Vertex c, Vertex d,
                             Color color, float normalX, float normalY,
                             float normalZ) {
        surfaceVertex(consumer, pose, a, color, normalX, normalY, normalZ);
        surfaceVertex(consumer, pose, b, color, normalX, normalY, normalZ);
        surfaceVertex(consumer, pose, c, color, normalX, normalY, normalZ);
        surfaceVertex(consumer, pose, d, color, normalX, normalY, normalZ);
    }

    private static void surfaceVertex(VertexConsumer consumer,
                                      PoseStack.Pose pose, Vertex vertex,
                                      Color color, float normalX,
                                      float normalY, float normalZ) {
        consumer.addVertex(pose.pose(), vertex.x(), vertex.y(), vertex.z())
            .setColor(color.red(), color.green(), color.blue(),
                SURFACE_ALPHA / 255.0F)
            .setUv(vertex.u(), vertex.v())
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, normalX, normalY, normalZ);
    }

    record Color(float red, float green, float blue) {
    }

    private record VisibleRange(AABB bounds, Color color) {
    }

    private static final class VisibilityAnimation {
        private float progress;

        private float advance(boolean visible, float frameSeconds) {
            float step = frameSeconds / ANIMATION_DURATION_SECONDS;
            this.progress = Math.clamp(this.progress
                + (visible ? step : -step), 0.0F, 1.0F);
            return easedScale(this.progress);
        }
    }

    private record Vertex(float x, float y, float z, float u, float v) {
    }
}
