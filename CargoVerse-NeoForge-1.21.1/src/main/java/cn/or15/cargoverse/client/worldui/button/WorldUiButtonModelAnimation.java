package cn.or15.cargoverse.client.worldui.button;

import cn.or15.cargoverse.worldui.button.WorldUiButtonKey;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;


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

    static void translate(PoseStack pose, Vec3 unitDirection, float progress, double travelMcpx) {
        double distance = progress * travelMcpx / 16.0D;
        pose.translate(unitDirection.x * distance, unitDirection.y * distance, unitDirection.z * distance);
    }

    private WorldUiButtonModelAnimation() {
    }
}
