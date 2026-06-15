package cn.or15.vstrade.client.preview;

import cn.or15.vstrade.VsKubeBridgeMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;

@EventBusSubscriber(modid = VsKubeBridgeMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class ShipSensorRangePreviewRenderer {
    private ShipSensorRangePreviewRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }

        ShipSensorRangePreview.validateCurrentLevel();
        ShipSensorRangePreview.ActivePreview preview = ShipSensorRangePreview.getActivePreview();
        if (preview == null || !preview.dimension().equals(minecraft.level.dimension())) {
            return;
        }

        Vec3 camera = event.getCamera().getPosition();
        double centerX = preview.pos().getX() + 0.5D + preview.offsetX();
        double centerZ = preview.pos().getZ() + 0.5D + preview.offsetZ();
        double minY = preview.pos().getY() + preview.offsetY();
        double maxY = minY + preview.widthZ();
        double halfWidthX = preview.widthX() / 2.0D;
        double halfWidthY = preview.widthY() / 2.0D;

        AABB box = new AABB(
            centerX - halfWidthX, minY, centerZ - halfWidthY,
            centerX + halfWidthX, maxY, centerZ + halfWidthY
        ).move(-camera.x, -camera.y, -camera.z);

        PoseStack poseStack = event.getPoseStack();
        VertexConsumer consumer = minecraft.renderBuffers().bufferSource().getBuffer(RenderType.lines());
        LevelRenderer.renderLineBox(poseStack, consumer, box, 0.40F, 0.80F, 1.00F, 1.00F);
        minecraft.renderBuffers().bufferSource().endBatch(RenderType.lines());
    }
}
