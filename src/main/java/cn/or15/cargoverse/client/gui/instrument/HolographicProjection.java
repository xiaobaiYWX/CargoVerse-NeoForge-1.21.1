package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.client.preview.CargoPreviewMeshes;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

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
    public HolographicProjection() {
        this(InstrumentInfo.localized("holographic_projection"));
    }

    public HolographicProjection(InstrumentInfo info) {
        // Keep the common instrument-construction API; model previews have no hover label.
        Objects.requireNonNull(info, "info");
    }

    public void render(CargoStructurePreviewSnapshot snapshot,
                       BlockState referenceState, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight,
                       int packedOverlay, Vec3 worldOrigin, Vec3 baseCenter,
                       Settings settings) {
        Objects.requireNonNull(referenceState, "referenceState");
        Objects.requireNonNull(poseStack, "poseStack");
        Objects.requireNonNull(buffers, "buffers");
        Objects.requireNonNull(worldOrigin, "worldOrigin");
        Objects.requireNonNull(baseCenter, "baseCenter");
        Objects.requireNonNull(settings, "settings");

        renderBase(referenceState, poseStack, buffers, packedLight,
            baseCenter);
        if (snapshot == null || snapshot.isEmpty()) return;

        poseStack.pushPose();
        try {
            applyModelTransform(snapshot, poseStack, baseCenter, settings);
            CargoPreviewMeshes.render(snapshot, poseStack, buffers, LightTexture.FULL_BRIGHT, packedOverlay);
        } finally {
            poseStack.popPose();
        }
    }

    /** The host already placed baseCenter in controller-local coordinates; rotate only the model. */
    static void applyModelTransform(CargoStructurePreviewSnapshot snapshot, PoseStack poseStack,
                                     Vec3 baseCenter, Settings settings) {
        poseStack.translate(baseCenter.x, baseCenter.y + BASE_HEIGHT + settings.modelHeight(), baseCenter.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(settings.resolvedYawDegrees()));
        float scale = settings.modelScale();
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-snapshot.sizeX() * 0.5D, 0.0D, -snapshot.sizeZ() * 0.5D);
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

    /** Scale/height use blocks; yaw is relative to the host's local horizontal facing (authored north). */
    public record Settings(float modelScale, double modelHeight,
                           float modelYawDegrees, Direction localFacing) {
        public Settings(float modelScale, double modelHeight) {
            this(modelScale, modelHeight, 0.0F, Direction.NORTH);
        }

        public Settings(float modelScale, double modelHeight, float modelYawDegrees) {
            this(modelScale, modelHeight, modelYawDegrees, Direction.NORTH);
        }

        public Settings {
            Objects.requireNonNull(localFacing, "localFacing");
            if (!localFacing.getAxis().isHorizontal()) throw new IllegalArgumentException("localFacing must be horizontal");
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

        float resolvedYawDegrees() {
            return 180.0F - localFacing.toYRot() + modelYawDegrees;
        }
    }
}
