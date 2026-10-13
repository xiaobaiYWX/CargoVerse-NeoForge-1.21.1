package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.network.PlayerTradePointConnectorSelectionPacket;
import cn.or15.cargoverse.playertrade.PlayerTradePointConnectorSessionService;
import cn.or15.cargoverse.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Renders the selected core tether and its component links. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class PlayerTradePointConnectionRenderer {
    private static Selection selection;

    public static void receive(
        PlayerTradePointConnectorSelectionPacket packet) {
        selection = packet.selected() ? new Selection(packet.dimension(),
            packet.corePos()) : null;
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage()
            != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (selection == null || level == null || minecraft.player == null
            || !minecraft.player.getMainHandItem().is(
                ModItems.PLAYER_TRADE_POINT_CONNECTOR.get())
            || !level.dimension().location().equals(selection.dimension())) {
            return;
        }
        if (!(level.getBlockEntity(selection.corePos())
            instanceof PlayerTradePointBlockEntity core)) return;

        Vec3 camera = event.getCamera().getPosition();
        Vec3 coreAnchor = Vec3.atCenterOf(core.getBlockPos()).add(0.0D,
            0.75D, 0.0D);
        Vec3 handAnchor = handAnchor(minecraft, event.getPartialTick()
            .getGameTimeDeltaPartialTick(true));
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers()
            .bufferSource();
        RenderType renderType = RenderType.lines();
        VertexConsumer consumer = buffers.getBuffer(renderType);

        renderLine(poseStack, consumer, coreAnchor.subtract(camera),
            handAnchor.subtract(camera), color(coreAnchor.distanceTo(
                minecraft.player.position())), 1.0F);
        for (Map.Entry<?, BlockPos> component
            : core.componentPositions().entrySet()) {
            Vec3 target = Vec3.atCenterOf(component.getValue()).add(0.0D,
                0.5D, 0.0D);
            renderLine(poseStack, consumer, coreAnchor.subtract(camera),
                target.subtract(camera), color(coreAnchor.distanceTo(target)),
                0.85F);
        }
        buffers.endBatch(renderType);
    }

    private static Vec3 handAnchor(Minecraft minecraft, float partialTick) {
        Vec3 eye = minecraft.player.getEyePosition(partialTick);
        Vec3 look = minecraft.player.getViewVector(partialTick);
        Vec3 right = look.cross(new Vec3(0.0D, 1.0D, 0.0D)).normalize();
        return eye.add(look.scale(0.45D)).add(right.scale(0.22D))
            .add(0.0D, -0.28D, 0.0D);
    }

    private static Color color(double distance) {
        float ratio = (float)Math.clamp(distance
            / PlayerTradePointConnectorSessionService.BINDING_RANGE,
            0.0D, 1.0D);
        if (ratio <= 0.5F) {
            float local = ratio * 2.0F;
            return new Color(local, 1.0F, 0.12F);
        }
        float local = (ratio - 0.5F) * 2.0F;
        return new Color(1.0F, 1.0F - local, 0.08F);
    }

    private static void renderLine(PoseStack poseStack,
        VertexConsumer consumer, Vec3 from, Vec3 to, Color color,
        float alpha) {
        Vec3 normal = to.subtract(from).normalize();
        PoseStack.Pose pose = poseStack.last();
        consumer.addVertex(pose.pose(), (float)from.x, (float)from.y,
                (float)from.z)
            .setColor(color.red(), color.green(), color.blue(), alpha)
            .setNormal(pose, (float)normal.x, (float)normal.y,
                (float)normal.z);
        consumer.addVertex(pose.pose(), (float)to.x, (float)to.y,
                (float)to.z)
            .setColor(color.red(), color.green(), color.blue(), alpha)
            .setNormal(pose, (float)normal.x, (float)normal.y,
                (float)normal.z);
    }

    private record Selection(ResourceLocation dimension, BlockPos corePos) {}
    private record Color(float red, float green, float blue) {}

    private PlayerTradePointConnectionRenderer() {}
}
