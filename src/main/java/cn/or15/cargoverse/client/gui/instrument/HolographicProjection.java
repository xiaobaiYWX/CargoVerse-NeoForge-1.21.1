package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.worldui.action.WorldUiInteractionService;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * A world-space hologram consisting of a fixed-size projector base and a
 * complete miniature block structure suspended above it.
 */
public final class HolographicProjection {
    public static final ResourceLocation BASE_MODEL =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "gui/instrument/holographic_projection");
    /** The authored base is one MCpx high. */
    public static final double BASE_HEIGHT = 1.0D / 16.0D;
    private static final Map<ResourceLocation, PartialModel> MODELS =
        new HashMap<>();
    private static final ResourceLocation WHITE_TEXTURE =
        ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final double BASE_HALF_SIZE = 0.5D;
    private static final double HIGHLIGHT_HEIGHT = BASE_HEIGHT + 0.002D;
    private static final double HIGHLIGHT_THICKNESS = 0.025D;
    private final InstrumentInfo info;

    public HolographicProjection() {
        this(InstrumentInfo.localized("holographic_projection"));
    }

    public HolographicProjection(InstrumentInfo info) {
        this.info = Objects.requireNonNull(info, "info");
    }

    public void render(CargoStructurePreviewSnapshot snapshot,
                       BlockState referenceState, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight,
                       int packedOverlay, Vec3 worldOrigin, Vec3 baseCenter,
                       Settings settings) {
        renderAtTime(snapshot, referenceState, poseStack, buffers, packedLight,
            packedOverlay, worldOrigin, baseCenter, settings, System.nanoTime());
    }

    void renderAtTime(CargoStructurePreviewSnapshot snapshot,
                      BlockState referenceState, PoseStack poseStack,
                      MultiBufferSource buffers, int packedLight,
                      int packedOverlay, Vec3 worldOrigin, Vec3 baseCenter,
                      Settings settings, long nowNanos) {
        Objects.requireNonNull(referenceState, "referenceState");
        Objects.requireNonNull(poseStack, "poseStack");
        Objects.requireNonNull(buffers, "buffers");
        Objects.requireNonNull(worldOrigin, "worldOrigin");
        Objects.requireNonNull(baseCenter, "baseCenter");
        Objects.requireNonNull(settings, "settings");

        renderBase(referenceState, poseStack, buffers, packedLight,
            baseCenter);
        renderHoverFeedback(poseStack, buffers, packedLight, packedOverlay,
            worldOrigin, baseCenter);
        if (snapshot == null || snapshot.isEmpty()) return;

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) return;
        int modelLight = modelLightAtTime(nowNanos);
        poseStack.pushPose();
        try {
            poseStack.translate(baseCenter.x,
                baseCenter.y + BASE_HEIGHT + settings.modelHeight(),
                baseCenter.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(settings.modelYawDegrees()));
            float scale = settings.modelScale();
            poseStack.scale(scale, scale, scale);
            poseStack.translate(-snapshot.sizeX() * 0.5D, 0.0D,
                -snapshot.sizeZ() * 0.5D);
            for (CargoStructurePreviewSnapshot.PreviewBlock block
                : snapshot.blocks()) {
                BlockState state = Block.stateById(block.stateId());
                if (state == null || state.isAir()) continue;
                poseStack.pushPose();
                poseStack.translate(block.x(), block.y(), block.z());
                minecraft.getBlockRenderer().renderSingleBlock(state,
                    poseStack, buffers, modelLight, packedOverlay,
                    ModelData.EMPTY, null);
                poseStack.popPose();
            }
        } finally {
            poseStack.popPose();
        }
    }

    static int modelLightAtTime(long nowNanos) {
        return InstrumentFlicker.light(nowNanos);
    }

    private static void renderBase(BlockState referenceState,
                                   PoseStack poseStack,
                                   MultiBufferSource buffers,
                                   int packedLight, Vec3 baseCenter) {
        poseStack.pushPose();
        poseStack.translate(baseCenter.x - 0.5D, baseCenter.y,
            baseCenter.z - 0.5D);
        CachedBuffers.partial(model(BASE_MODEL), referenceState)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();
    }

    private static synchronized PartialModel model(ResourceLocation location) {
        return MODELS.computeIfAbsent(location, PartialModel::of);
    }

    private void renderHoverFeedback(PoseStack poseStack,
                                     MultiBufferSource buffers,
                                     int packedLight, int packedOverlay,
                                     Vec3 worldOrigin, Vec3 baseCenter) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null
            || minecraft.screen != null || minecraft.options.hideGui) return;
        Vec3 eye = minecraft.player.getEyePosition();
        Vec3 direction = minecraft.player.getViewVector(1.0F);
        if (Math.abs(direction.y) < 1.0E-7D) return;
        Vec3 center = worldOrigin.add(baseCenter);
        double distance = (center.y + HIGHLIGHT_HEIGHT - eye.y) / direction.y;
        double reach = Math.sqrt(
            WorldUiInteractionService.DEFAULT_MAX_REACH_SQUARED)
            + WorldUiInteractionService.DEFAULT_PLANE_TOLERANCE;
        if (distance < 0.0D || distance > reach) return;
        Vec3 hit = eye.add(direction.scale(distance));
        if (Math.abs(hit.x - center.x) > BASE_HALF_SIZE
            || Math.abs(hit.z - center.z) > BASE_HALF_SIZE) return;

        drawBaseOutline(poseStack, buffers, packedLight, packedOverlay,
            baseCenter);
        InstrumentHoverHud.offer(this.info, eye.distanceToSqr(hit));
    }

    private static void drawBaseOutline(PoseStack poseStack,
                                        MultiBufferSource buffers,
                                        int packedLight, int packedOverlay,
                                        Vec3 baseCenter) {
        double left = baseCenter.x - BASE_HALF_SIZE;
        double right = baseCenter.x + BASE_HALF_SIZE;
        double top = baseCenter.z - BASE_HALF_SIZE;
        double bottom = baseCenter.z + BASE_HALF_SIZE;
        double y = baseCenter.y + HIGHLIGHT_HEIGHT;
        VertexConsumer consumer = buffers.getBuffer(
            RenderType.entityTranslucent(WHITE_TEXTURE));
        horizontalQuad(consumer, poseStack.last(), left, top, right,
            top + HIGHLIGHT_THICKNESS, y, packedLight, packedOverlay);
        horizontalQuad(consumer, poseStack.last(), left,
            bottom - HIGHLIGHT_THICKNESS, right, bottom, y,
            packedLight, packedOverlay);
        horizontalQuad(consumer, poseStack.last(), left,
            top + HIGHLIGHT_THICKNESS, left + HIGHLIGHT_THICKNESS,
            bottom - HIGHLIGHT_THICKNESS, y, packedLight, packedOverlay);
        horizontalQuad(consumer, poseStack.last(),
            right - HIGHLIGHT_THICKNESS, top + HIGHLIGHT_THICKNESS,
            right, bottom - HIGHLIGHT_THICKNESS, y,
            packedLight, packedOverlay);
    }

    private static void horizontalQuad(VertexConsumer consumer,
                                       PoseStack.Pose pose,
                                       double x0, double z0,
                                       double x1, double z1, double y,
                                       int packedLight, int packedOverlay) {
        horizontalVertex(consumer, pose, x0, y, z0, 0.0F, 0.0F,
            packedLight, packedOverlay);
        horizontalVertex(consumer, pose, x0, y, z1, 0.0F, 1.0F,
            packedLight, packedOverlay);
        horizontalVertex(consumer, pose, x1, y, z1, 1.0F, 1.0F,
            packedLight, packedOverlay);
        horizontalVertex(consumer, pose, x1, y, z0, 1.0F, 0.0F,
            packedLight, packedOverlay);
    }

    private static void horizontalVertex(VertexConsumer consumer,
                                         PoseStack.Pose pose,
                                         double x, double y, double z,
                                         float u, float v,
                                         int packedLight, int packedOverlay) {
        int color = CargoUiPalette.ACCENT;
        consumer.addVertex(pose.pose(), (float)x, (float)y, (float)z)
            .setColor(color >>> 16 & 0xFF, color >>> 8 & 0xFF,
                color & 0xFF, color >>> 24 & 0xFF)
            .setUv(u, v)
            .setOverlay(packedOverlay)
            .setLight(packedLight)
            .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    /** World-space controls; scale/height use blocks and yaw uses degrees. */
    public record Settings(float modelScale, double modelHeight,
                           float modelYawDegrees) {
        public Settings(float modelScale, double modelHeight) {
            this(modelScale, modelHeight, 0.0F);
        }

        public Settings {
            if (!Float.isFinite(modelScale) || modelScale <= 0.0F) {
                throw new IllegalArgumentException(
                    "modelScale must be finite and positive");
            }
            if (!Double.isFinite(modelHeight) || modelHeight < 0.0D) {
                throw new IllegalArgumentException(
                    "modelHeight must be finite and non-negative");
            }
            if (!Float.isFinite(modelYawDegrees)) {
                throw new IllegalArgumentException(
                    "modelYawDegrees must be finite");
            }
        }
    }
}
