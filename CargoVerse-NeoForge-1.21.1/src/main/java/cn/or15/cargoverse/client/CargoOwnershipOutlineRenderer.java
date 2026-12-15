package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.CargoOwnershipOutlines;
import cn.or15.cargoverse.network.CargoOwnershipOutlinesPacket;
import cn.or15.cargoverse.trademap.TradeMapWorldPosition;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllSpecialTextures;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import java.util.ArrayList;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class CargoOwnershipOutlineRenderer {
    private static final double RANGE_SQUARED = CargoOwnershipOutlines.RANGE * CargoOwnershipOutlines.RANGE;
    private static final long PULSE_MILLIS = 1200;
    private static final int EXPIRY_TICKS = 3 * CargoOwnershipOutlines.UPDATE_INTERVAL_TICKS;
    private static final double EDGE_HALF_WIDTH = 1.0 / 32.0;
    private static final double OUTLINE_OFFSET = 0.06;
    private static Snapshot snapshot;

    private CargoOwnershipOutlineRenderer() {}

    public static void receive(CargoOwnershipOutlinesPacket packet) {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level != null && CargoOwnershipOutlines.isActive(minecraft.player)
            && level.dimension().location().equals(packet.dimension())) {
            snapshot = new Snapshot(level, packet, level.getGameTime() + EXPIRY_TICKS);
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (snapshot != null && (snapshot.level() != minecraft.level
            || !CargoOwnershipOutlines.isActive(minecraft.player)
            || snapshot.level().getGameTime() >= snapshot.expiresAt())) snapshot = null;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        snapshot = null;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || snapshot == null) return;
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (snapshot.level() != level || minecraft.screen != null || minecraft.options.hideGui
            || !CargoOwnershipOutlines.isActive(minecraft.player)) return;

        var outlines = snapshot.outlines();
        if (outlines.subLevels().isEmpty()) return;
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 viewer = TradeMapWorldPosition.project(level, minecraft.player.getPosition(partialTick));
        Vec3 camera = event.getCamera().getPosition();
        var poseStack = event.getPoseStack();
        var buffers = minecraft.renderBuffers().bufferSource();
        var edgeType = RenderType.debugFilledBox();
        var faceType = RenderType.entityTranslucentEmissive(AllSpecialTextures.GLUE.getLocation(), false);
        double phase = (Util.getMillis() % PULSE_MILLIS) * (2 * Math.PI / PULSE_MILLIS);
        float pulse = (float) Math.cos(phase);
        float brightness = 0.82F + 0.18F * pulse;
        float faceAlpha = 0.35F + 0.15F * pulse;

        var subLevels = SubLevelContainer.getContainer(level);
        var visible = new ArrayList<CargoSubLevelRenderBounds>();
        var edges = buffers.getBuffer(edgeType);
        for (var id : outlines.subLevels()) {
            var bounds = CargoSubLevelRenderBounds.find(subLevels, id, partialTick);
            if (bounds == null || bounds.distanceToSqr(viewer) > RANGE_SQUARED) continue;
            visible.add(bounds);
            bounds.pushCameraRelativePose(poseStack, camera);
            renderEdges(poseStack, edges, bounds.relativeBounds().inflate(OUTLINE_OFFSET), brightness);
            poseStack.popPose();
        }
        buffers.endBatch(edgeType);

        if (visible.isEmpty()) return;
        var faces = buffers.getBuffer(faceType);
        for (var bounds : visible) {
            bounds.pushCameraRelativePose(poseStack, camera);
            var localCamera = bounds.pose().transformPositionInverse(camera);
            var pivot = bounds.pose().rotationPoint();
            renderFaces(poseStack.last(), faces, bounds.relativeBounds().inflate(OUTLINE_OFFSET),
                localCamera.subtract(pivot.x(), pivot.y(), pivot.z()), faceAlpha);
            poseStack.popPose();
        }
        buffers.endBatch(faceType);
    }

    private static void renderEdges(PoseStack pose, VertexConsumer edges, AABB box, float brightness) {
        double edge = EDGE_HALF_WIDTH;
        for (int first = 0; first < 2; first++) {
            double x = first == 0 ? box.minX : box.maxX;
            double y = first == 0 ? box.minY : box.maxY;
            for (int second = 0; second < 2; second++) {
                double otherY = second == 0 ? box.minY : box.maxY;
                double z = second == 0 ? box.minZ : box.maxZ;
                LevelRenderer.addChainedFilledBoxVertices(pose, edges,
                    box.minX - edge, y - edge, z - edge, box.maxX + edge, y + edge, z + edge,
                    0.25F * brightness, 0.9F * brightness, brightness, 1.0F);
                LevelRenderer.addChainedFilledBoxVertices(pose, edges,
                    x - edge, box.minY - edge, z - edge, x + edge, box.maxY + edge, z + edge,
                    0.25F * brightness, 0.9F * brightness, brightness, 1.0F);
                LevelRenderer.addChainedFilledBoxVertices(pose, edges,
                    x - edge, otherY - edge, box.minZ - edge, x + edge, otherY + edge, box.maxZ + edge,
                    0.25F * brightness, 0.9F * brightness, brightness, 1.0F);
            }
        }
    }

    private static void renderFaces(PoseStack.Pose pose, VertexConsumer faces, AABB box, Vec3 camera, float alpha) {
        Vec3 min = new Vec3(box.minX, box.minY, box.minZ);
        Vec3 x = new Vec3(box.getXsize(), 0, 0);
        Vec3 y = new Vec3(0, box.getYsize(), 0);
        Vec3 z = new Vec3(0, 0, box.getZsize());
        boolean inside = box.contains(camera);
        if (inside || camera.x <= box.minX) face(pose, faces, min, z, y, alpha);
        if (inside || camera.x >= box.maxX) face(pose, faces, min.add(x), z, y, alpha);
        if (inside || camera.y <= box.minY) face(pose, faces, min, x, z, alpha);
        if (inside || camera.y >= box.maxY) face(pose, faces, min.add(y), x, z, alpha);
        if (inside || camera.z <= box.minZ) face(pose, faces, min, x, y, alpha);
        if (inside || camera.z >= box.maxZ) face(pose, faces, min.add(z), x, y, alpha);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer faces, Vec3 corner,
                             Vec3 across, Vec3 up, float alpha) {
        float u = (float) across.length();
        float v = (float) up.length();
        Vec3 normal = across.cross(up).normalize();
        vertex(pose, faces, corner, normal, 0, 0, alpha);
        vertex(pose, faces, corner.add(across), normal, u, 0, alpha);
        vertex(pose, faces, corner.add(across).add(up), normal, u, v, alpha);
        vertex(pose, faces, corner.add(up), normal, 0, v, alpha);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer faces, Vec3 pos, Vec3 normal,
                               float u, float v, float alpha) {
        faces.addVertex(pose.pose(), (float) pos.x, (float) pos.y, (float) pos.z)
            .setColor(0.25F, 0.9F, 1.0F, alpha).setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }

    private record Snapshot(ClientLevel level, CargoOwnershipOutlinesPacket outlines, long expiresAt) {}
}
