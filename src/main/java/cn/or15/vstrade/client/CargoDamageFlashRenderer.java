package cn.or15.vstrade.client;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.network.CargoDamageFlashPacket;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;
import org.joml.Vector3dc;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

@EventBusSubscriber(modid = VsKubeBridgeMod.MOD_ID, value = Dist.CLIENT)
public final class CargoDamageFlashRenderer {
    private static final long DURATION_MILLIS = 900L;
    private static final long FLASH_HALF_PERIOD_MILLIS = 110L;
    private static final Map<Long, Flash> ACTIVE = new HashMap<>();

    private CargoDamageFlashRenderer() {
    }

    public static void receive(CargoDamageFlashPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        ACTIVE.put(packet.shipId(), new Flash(packet, System.currentTimeMillis()));
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            ACTIVE.clear();
            return;
        }

        long now = System.currentTimeMillis();
        Vec3 camera = event.getCamera().getPosition();
        Iterator<Flash> iterator = ACTIVE.values().iterator();
        while (iterator.hasNext()) {
            Flash flash = iterator.next();
            long age = now - flash.startedAtMillis();
            if (age < 0L || age >= DURATION_MILLIS) {
                iterator.remove();
                continue;
            }
            if ((age / FLASH_HALF_PERIOD_MILLIS & 1L) != 0L) {
                continue;
            }
            renderFlash(event.getPoseStack(), minecraft, camera, flash.packet());
        }
    }

    private static void renderFlash(PoseStack poseStack,
                                    Minecraft minecraft,
                                    Vec3 camera,
                                    CargoDamageFlashPacket packet) {
        ClientSubLevel subLevel = findSubLevel(minecraft, packet.physicsId());
        if (subLevel == null) {
            return;
        }
        Pose3dc renderPose = subLevel.renderPose();
        BoundingBox3ic bounds = subLevel.getPlot().getBoundingBox();
        if (renderPose == null || bounds == null) {
            return;
        }
        Vector3dc position = renderPose.position();
        Vector3dc rotationPoint = renderPose.rotationPoint();
        Vector3dc scale = renderPose.scale();
        AABB localBox = bounds.toAABB().move(-rotationPoint.x(), -rotationPoint.y(), -rotationPoint.z());

        poseStack.pushPose();
        poseStack.translate(position.x() - camera.x, position.y() - camera.y, position.z() - camera.z);
        poseStack.mulPose(new Quaternionf(renderPose.orientation()));
        poseStack.scale((float) scale.x(), (float) scale.y(), (float) scale.z());

        VertexConsumer fill = minecraft.renderBuffers().bufferSource().getBuffer(RenderType.debugFilledBox());
        LevelRenderer.addChainedFilledBoxVertices(poseStack, fill,
            localBox.minX, localBox.minY, localBox.minZ,
            localBox.maxX, localBox.maxY, localBox.maxZ,
            1.0F, 0.38F, 0.03F, 0.22F);
        minecraft.renderBuffers().bufferSource().endBatch(RenderType.debugFilledBox());

        VertexConsumer lines = minecraft.renderBuffers().bufferSource().getBuffer(RenderType.lines());
        LevelRenderer.renderLineBox(poseStack, lines, localBox, 1.0F, 0.55F, 0.08F, 0.85F);
        minecraft.renderBuffers().bufferSource().endBatch(RenderType.lines());
        poseStack.popPose();
    }

    private static ClientSubLevel findSubLevel(Minecraft minecraft, String physicsId) {
        if (minecraft.level == null || physicsId == null || physicsId.isBlank()) {
            return null;
        }
        try {
            var subLevel = SubLevelContainer.getContainer(minecraft.level).getSubLevel(java.util.UUID.fromString(physicsId));
            return subLevel instanceof ClientSubLevel clientSubLevel ? clientSubLevel : null;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private record Flash(CargoDamageFlashPacket packet, long startedAtMillis) {
    }
}
