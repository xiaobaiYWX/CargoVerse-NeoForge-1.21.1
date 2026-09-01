package cn.or15.cargoverse.client.worldui.button;

import cn.or15.cargoverse.worldui.button.WorldUiButtonKey;
import cn.or15.cargoverse.worldui.button.WorldUiButtonRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

/** Applies a reusable local-space transform to an independently rendered model part. */
public final class WorldUiButtonModelAnimation {
    public static float progress(ClientLevel level, ResourceLocation definitionId,
                                 BlockPos controllerPos, String surfaceId,
                                 String elementId) {
        if (level == null) return 0.0F;
        return WorldUiButtonAnimations.progress(new WorldUiButtonKey(
            level.dimension().location(), definitionId, controllerPos,
            surfaceId, elementId));
    }

    /**
     * Moves a model part along a caller-provided local direction. Direction is
     * normalized; distance comes from the registered animation specification.
     */
    public static float translate(PoseStack poseStack, ClientLevel level,
                                  ResourceLocation definitionId,
                                  BlockPos controllerPos, String surfaceId,
                                  String elementId, Vec3 localDirection) {
        Objects.requireNonNull(poseStack, "poseStack");
        Objects.requireNonNull(localDirection, "localDirection");
        if (level == null || localDirection.lengthSqr() <= 1.0E-12D) return 0.0F;
        WorldUiButtonKey key = new WorldUiButtonKey(level.dimension().location(),
            definitionId, controllerPos, surfaceId, elementId);
        float progress = WorldUiButtonAnimations.progress(key);
        double travelMcpx = WorldUiButtonRegistry.GLOBAL.get(key)
            .map(spec -> spec.animation().modelTravelMcpx()).orElse(0.0D);
        Vec3 offset = localDirection.normalize()
            .scale(progress * travelMcpx / 16.0D);
        poseStack.translate(offset.x, offset.y, offset.z);
        return progress;
    }

    private WorldUiButtonModelAnimation() {
    }
}
