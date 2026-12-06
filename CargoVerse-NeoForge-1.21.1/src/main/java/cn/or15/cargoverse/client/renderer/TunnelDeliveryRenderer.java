package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.network.TunnelDeliveryPacket;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import java.util.ArrayDeque;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Client-only models. No entities are spawned and no cargo is held in the animation. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class TunnelDeliveryRenderer {
    private static final int MAX_VISIBLE_DELIVERIES = 64;
    private static final double RENDER_DISTANCE_SQ = 64 * 64;
    private static final float MODEL_SCALE = 0.72F;
    private static final double MODEL_BASE_Y = 5.5 / 16;
    private static final PartialModel ROBOT =
        ModPartialModels.block("logistics_tunnel/delivery_robot");
    private static final ArrayDeque<Delivery> ACTIVE = new ArrayDeque<>();
    private static ClientLevel currentLevel;

    public static void registerModel(ModelEvent.RegisterAdditional event) {
        event.register(ModelResourceLocation.standalone(ROBOT.modelLocation()));
    }

    public static void receive(TunnelDeliveryPacket packet) {
        var level = Minecraft.getInstance().level;
        updateLevel(level);
        if (level == null || !level.dimension().location().equals(packet.dimension())) return;
        long started = Math.min(level.getGameTime(), packet.startedTick());
        var track = new TunnelDeliveryTrack(packet.path());
        if (track.finished(level.getGameTime() - started)) return;
        if (ACTIVE.size() == MAX_VISIBLE_DELIVERIES) ACTIVE.removeFirst();
        ACTIVE.addLast(new Delivery(track, started));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        updateLevel(level);
        if (level != null && !ACTIVE.isEmpty()) {
            long now = level.getGameTime();
            ACTIVE.removeIf(delivery -> delivery.track().finished(now - delivery.started()));
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || ACTIVE.isEmpty()) return;
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || currentLevel != minecraft.level) return;
        var view = event.getCamera().getPosition();
        var poses = event.getPoseStack();
        var buffers = minecraft.renderBuffers().bufferSource();
        var layer = RenderType.cutout();
        var frustum = event.getFrustum();
        long tick = currentLevel.getGameTime();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        boolean drewRobot = false;
        for (var delivery : ACTIVE) {
            double age = tick - delivery.started() + partialTick;
            for (int i = 0; i < TunnelDeliveryTrack.ROBOTS_PER_DELIVERY; i++) {
                var pose = delivery.track().sample(age, i);
                if (pose == null) continue;
                var point = pose.position();
                if (point.distanceToSqr(view) > RENDER_DISTANCE_SQ
                    || !frustum.isVisible(new AABB(point, point).inflate(0.75))) continue;
                var block = BlockPos.containing(point.x, point.y - TunnelDeliveryTrack.RAIL_HEIGHT + 1.0E-5, point.z);
                if (!currentLevel.hasChunk(block.getX() >> 4, block.getZ() >> 4)) continue;
                var state = currentLevel.getBlockState(block);
                if (!(state.getBlock() instanceof PlayerTradeLogisticsTunnelBlock)) continue;

                poses.pushPose();
                poses.translate(point.x - view.x, point.y - view.y, point.z - view.z);
                poses.mulPose(Axis.YP.rotationDegrees(pose.yaw()));
                poses.mulPose(Axis.XP.rotationDegrees(pose.pitch()));
                poses.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
                poses.translate(-0.5, -MODEL_BASE_Y, -0.5);
                CachedBuffers.partial(ROBOT, state).light(LevelRenderer.getLightColor(currentLevel, block))
                    .renderInto(poses, buffers.getBuffer(layer));
                poses.popPose();
                drewRobot = true;
            }
        }
        if (drewRobot) buffers.endBatch(layer);
    }

    private static void updateLevel(ClientLevel level) {
        if (currentLevel == level) return;
        ACTIVE.clear();
        currentLevel = level;
    }

    private record Delivery(TunnelDeliveryTrack track, long started) {}

    private TunnelDeliveryRenderer() {}
}
