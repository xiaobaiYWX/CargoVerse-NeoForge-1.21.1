package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.network.CargoDamageFlashPacket;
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

@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class CargoDamageFlashRenderer {
    private static final int FLASH_COUNT = 3;
    private static final long FLASH_CYCLE_MILLIS = 600L;
    private static final long FADE_OUT_MILLIS = 450L;
    private static final long FINAL_FADE_MILLIS = 450L;
    private static final long FULL_FLASH_DURATION_MILLIS = FLASH_COUNT * FLASH_CYCLE_MILLIS;
    private static final long DURATION_MILLIS = FULL_FLASH_DURATION_MILLIS + FINAL_FADE_MILLIS;
    private static final long COOLDOWN_MILLIS = 2000L;
    private static final Map<Long, Flash> ACTIVE = new HashMap<>();
    private static final Map<Long, Long> NEXT_ALLOWED_AT = new HashMap<>();

    private CargoDamageFlashRenderer() {
    }

    public static void receive(CargoDamageFlashPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < NEXT_ALLOWED_AT.getOrDefault(packet.shipId(), 0L)) {
            return;
        }
        ACTIVE.put(packet.shipId(), new Flash(packet, now));
        NEXT_ALLOWED_AT.put(packet.shipId(), now + DURATION_MILLIS + COOLDOWN_MILLIS);
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            ACTIVE.clear();
            NEXT_ALLOWED_AT.clear();
            return;
        }

        long now = System.currentTimeMillis();
        NEXT_ALLOWED_AT.entrySet().removeIf(entry -> now >= entry.getValue());
        Vec3 camera = event.getCamera().getPosition();
        Iterator<Flash> iterator = ACTIVE.values().iterator();
        while (iterator.hasNext()) {
            Flash flash = iterator.next();
            long age = now - flash.startedAtMillis();
            if (age < 0L || age >= DURATION_MILLIS) {
                iterator.remove();
                continue;
            }
            renderFlash(event.getPoseStack(), minecraft, camera, flash.packet(), flashAlpha(age));
        }
    }

    private static float flashAlpha(long ageMillis) {
        if (ageMillis >= FULL_FLASH_DURATION_MILLIS) {
            float progress = (ageMillis - FULL_FLASH_DURATION_MILLIS) / (float) FINAL_FADE_MILLIS;
            float eased = progress * progress * (3.0F - 2.0F * progress);
            return Math.max(0.0F, 1.0F - eased);
        }
        long cycleAge = Math.floorMod(ageMillis, FLASH_CYCLE_MILLIS);
        if (cycleAge < FADE_OUT_MILLIS) {
            float progress = cycleAge / (float) FADE_OUT_MILLIS;
            float eased = progress * progress * (3.0F - 2.0F * progress);
            return 1.0F - 0.88F * eased;
        }
        float progress = (cycleAge - FADE_OUT_MILLIS) / (float) (FLASH_CYCLE_MILLIS - FADE_OUT_MILLIS);
        float eased = 1.0F - (1.0F - progress) * (1.0F - progress);
        return 0.12F + 0.88F * eased;
    }

    private static void renderFlash(PoseStack poseStack,
                                    Minecraft minecraft,
                                    Vec3 camera,
                                    CargoDamageFlashPacket packet,
                                    float alpha) {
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
            1.0F, 0.38F, 0.03F, 0.26F * alpha);
        minecraft.renderBuffers().bufferSource().endBatch(RenderType.debugFilledBox());

        VertexConsumer lines = minecraft.renderBuffers().bufferSource().getBuffer(RenderType.lines());
        LevelRenderer.renderLineBox(poseStack, lines, localBox, 1.0F, 0.55F, 0.08F, 0.90F * alpha);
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
