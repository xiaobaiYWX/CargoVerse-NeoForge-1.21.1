package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.locator.CargoOperationArea;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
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
import net.minecraft.world.level.block.entity.BlockEntity;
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
    static final double VISIBILITY_DISTANCE = 8.0D;
    private static final int SCAN_CHUNK_RADIUS = 8;
    private static final long SCAN_INTERVAL_TICKS = 10L;
    private static final float ANIMATION_DURATION_SECONDS = 0.20F;
    private static final double SURFACE_OFFSET = 0.002D;
    private static final double ICON_Y_OFFSET = 1.5D / 16.0D;
    private static final double ICON_SIZE_RATIO = 0.75D;
    private static final double ICON_MAX_SIZE = 10.0D;
    private static final ResourceLocation LOADING_ICON =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "textures/misc/cargo_locator/load.png");
    private static final ResourceLocation UNLOADING_ICON =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "textures/misc/cargo_locator/unload.png");

    private static ClientLevel cachedLevel;
    private static List<CachedArea> cachedPoints = List.of();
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
        List<VisibleRange> visibleRanges = new ArrayList<>();

        for (CachedArea point : cachedPoints) {
            if (point.blockEntity().isRemoved()
                || point.blockEntity().getLevel() != level) continue;
            if (point.blockEntity() instanceof cn.or15.cargoverse.playertrade.PlayerTradeAreaController terminal
                && !terminal.isAreaUsable()) continue;
            AABB bounds = point.area().areaBounds();
            boolean targetVisible = isVisible(point.area().locatorType(), bounds,
                viewer);
            BlockPos key = point.blockEntity().getBlockPos().immutable();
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
            Color color = point.area() instanceof cn.or15.cargoverse.playertrade.PlayerTradeAreaController terminal
                && terminal.areaType() == cn.or15.cargoverse.playertrade.PlayerTradeAreaType.MANAGEMENT
                ? new Color(0.25F, 0.9F, 0.35F) : point.area() instanceof cn.or15.cargoverse.blockentity.PlayerBioPackerBlockEntity
                    ? new Color(1F, .85F, .15F) : colorFor(point.area().locatorType());
            AABB relative = scaleFromCenter(bounds, scale)
                .move(-camera.x, -camera.y, -camera.z)
                .inflate(SURFACE_OFFSET);
            visibleRanges.add(new VisibleRange(relative, color,
                point.area() instanceof cn.or15.cargoverse.blockentity.PlayerBioPackerBlockEntity
                    ? net.minecraft.resources.ResourceLocation.parse("cargoverse:biological_recognition") : iconFor(point.area().locatorType())));
        }

        if (visibleRanges.isEmpty()) return;

        renderGradientSides(poseStack, buffers, visibleRanges);
        renderIconBatch(poseStack, buffers, visibleRanges, LOADING_ICON);
        renderIconBatch(poseStack, buffers, visibleRanges, UNLOADING_ICON);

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

    static ResourceLocation iconFor(CargoLocatorType type) {
        return switch (type) {
            case LOADING -> LOADING_ICON;
            case UNLOADING -> UNLOADING_ICON;
            case SPAWN -> ResourceLocation.withDefaultNamespace(
                "textures/misc/white.png");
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

        List<CachedArea> points = new ArrayList<>();
        Set<BlockPos> pointPositions = new HashSet<>();
        for (int x = chunkX - SCAN_CHUNK_RADIUS;
             x <= chunkX + SCAN_CHUNK_RADIUS; x++) {
            for (int z = chunkZ - SCAN_CHUNK_RADIUS;
                 z <= chunkZ + SCAN_CHUNK_RADIUS; z++) {
                LevelChunk chunk = level.getChunkSource().getChunk(x, z,
                    ChunkStatus.FULL, false);
                if (chunk == null) continue;
                chunk.getBlockEntities().values().forEach(blockEntity -> {
                    // A player terminal is the single owner/renderer of its ground-plane area.
                    if (blockEntity instanceof CargoOperationArea area
                        && (!(blockEntity instanceof cn.or15.cargoverse.playertrade.PlayerTradeAreaController terminal) || terminal.isAreaUsable())) {
                        points.add(new CachedArea(blockEntity, area));
                        pointPositions.add(blockEntity.getBlockPos().immutable());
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

    private static void renderGradientSides(PoseStack poseStack,
        MultiBufferSource.BufferSource buffers, List<VisibleRange> ranges) {
        // Structure quads keep normal depth testing but only write color.
        // Transparent pixels therefore cannot occlude later particles,
        // shader clouds, or the area's own floor icon through the depth buffer.
        RenderType type = RenderType.debugStructureQuads();
        VertexConsumer consumer = buffers.getBuffer(type);
        PoseStack.Pose pose = poseStack.last();
        for (VisibleRange range : ranges) {
            renderGradientSides(consumer, pose, range.bounds(), range.color());
        }
        buffers.endBatch(type);
    }

    private static void renderGradientSides(VertexConsumer consumer,
        PoseStack.Pose pose, AABB box, Color color) {
        double topY = box.minY + (box.maxY - box.minY) * 0.5D;

        gradientQuad(consumer, pose,
            box.minX, box.minY, box.minZ, box.minX, box.minY, box.maxZ,
            box.minX, topY, box.maxZ, box.minX, topY, box.minZ, color);
        gradientQuad(consumer, pose,
            box.maxX, box.minY, box.maxZ, box.maxX, box.minY, box.minZ,
            box.maxX, topY, box.minZ, box.maxX, topY, box.maxZ, color);
        gradientQuad(consumer, pose,
            box.maxX, box.minY, box.minZ, box.minX, box.minY, box.minZ,
            box.minX, topY, box.minZ, box.maxX, topY, box.minZ, color);
        gradientQuad(consumer, pose,
            box.minX, box.minY, box.maxZ, box.maxX, box.minY, box.maxZ,
            box.maxX, topY, box.maxZ, box.minX, topY, box.maxZ, color);
    }

    private static void gradientQuad(VertexConsumer consumer,
        PoseStack.Pose pose, double ax, double ay, double az,
        double bx, double by, double bz, double cx, double cy, double cz,
        double dx, double dy, double dz, Color color) {
        colorVertex(consumer, pose, ax, ay, az, color, 1.0F);
        colorVertex(consumer, pose, bx, by, bz, color, 1.0F);
        colorVertex(consumer, pose, cx, cy, cz, color, 0.0F);
        colorVertex(consumer, pose, dx, dy, dz, color, 0.0F);
    }

    private static void colorVertex(VertexConsumer consumer,
        PoseStack.Pose pose, double x, double y, double z, Color color,
        float alpha) {
        consumer.addVertex(pose.pose(), (float)x, (float)y, (float)z)
            .setColor(color.red(), color.green(), color.blue(), alpha);
    }

    private static void renderIconBatch(PoseStack poseStack,
        MultiBufferSource.BufferSource buffers, List<VisibleRange> ranges,
        ResourceLocation texture) {
        if (ranges.stream().noneMatch(range -> range.icon().equals(texture))) {
            return;
        }
        RenderType type = RenderType.entityTranslucentEmissive(texture);
        VertexConsumer consumer = buffers.getBuffer(type);
        for (VisibleRange range : ranges) {
            if (range.icon().equals(texture)) {
                renderBottomIcon(poseStack, consumer, range.bounds());
            }
        }
        buffers.endBatch(type);
    }

    private static void renderBottomIcon(PoseStack poseStack,
        VertexConsumer consumer, AABB box) {
        PoseStack.Pose pose = poseStack.last();
        double size = Math.min(ICON_MAX_SIZE, Math.min(
            box.maxX - box.minX, box.maxZ - box.minZ) * ICON_SIZE_RATIO);
        double centerX = (box.minX + box.maxX) * 0.5D;
        double centerZ = (box.minZ + box.maxZ) * 0.5D;
        double half = size * 0.5D;
        double y = box.minY + ICON_Y_OFFSET;
        texturedVertex(consumer, pose, centerX - half, y, centerZ - half,
            0.0F, 0.0F);
        texturedVertex(consumer, pose, centerX - half, y, centerZ + half,
            0.0F, 1.0F);
        texturedVertex(consumer, pose, centerX + half, y, centerZ + half,
            1.0F, 1.0F);
        texturedVertex(consumer, pose, centerX + half, y, centerZ - half,
            1.0F, 0.0F);
    }

    private static void texturedVertex(VertexConsumer consumer,
        PoseStack.Pose pose, double x, double y, double z, float u, float v) {
        consumer.addVertex(pose.pose(), (float)x, (float)y, (float)z)
            .setColor(1.0F, 1.0F, 1.0F, 1.0F)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    record Color(float red, float green, float blue) {
    }

    private record VisibleRange(AABB bounds, Color color,
                                ResourceLocation icon) {
    }

    private record CachedArea(BlockEntity blockEntity,
                              CargoOperationArea area) {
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
}
