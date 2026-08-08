package cn.or15.vstrade.client;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.block.CargoRailBlock;
import cn.or15.vstrade.block.CargoRailSideBlock;
import cn.or15.vstrade.blockentity.CargoRailBlockEntity;
import cn.or15.vstrade.network.PlaceCargoRailPathPacket;
import cn.or15.vstrade.rail.CargoRailPlacementPath;
import cn.or15.vstrade.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = VsKubeBridgeMod.MOD_ID, value = Dist.CLIENT)
public final class CargoRailPlacementClient {
    private static Endpoint start;
    private static Object selectedLevel;

    private CargoRailPlacementClient() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().isClientSide || event.getHand() != InteractionHand.MAIN_HAND
            || !event.getEntity().getMainHandItem().is(ModItems.CARGO_RAIL.get())) return;
        if (event.getEntity().isShiftKeyDown()) {
            if (start == null) return;
            cancelVanillaUse(event);
            cancel(true);
            return;
        }

        boolean hitRail = railCenter(event.getPos(), event.getLevel().getBlockState(event.getPos())) != null;
        // A connection session may only start from an existing rail. With no
        // active session, every other click remains ordinary BlockItem use.
        if (start == null && !hitRail) return;
        cancelVanillaUse(event);

        Endpoint clicked = endpoint(event.getHitVec(), event.getEntity());
        if (clicked == null) return;
        if (start == null) {
            if (!hasCapacity(clicked.pos)) return;
            start = clicked;
            selectedLevel = event.getLevel();
            event.getEntity().displayClientMessage(Component.translatable("message.cargoverse.rail.start_selected"), true);
            return;
        }

        CargoRailPlacementPath path = hasCapacity(start.pos) && hasCapacity(clicked.pos)
            ? CargoRailPlacementPath.solve(start.pos, start.axis, start.face,
                clicked.pos, clicked.axis, clicked.face)
            : null;
        if (path != null && path.validate(event.getLevel(), start.pos, clicked.pos)
            == CargoRailPlacementPath.Validation.VALID) {
            PacketDistributor.sendToServer(new PlaceCargoRailPathPacket(start.pos, start.axis, start.face,
                clicked.pos, clicked.axis, clicked.face));
            cancel(false);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (start != null && (minecraft.player == null || minecraft.level == null
            || minecraft.level != selectedLevel
            || !minecraft.player.getMainHandItem().is(ModItems.CARGO_RAIL.get()))) cancel(false);
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (start == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || minecraft.hitResult == null
            || minecraft.hitResult.getType() != HitResult.Type.BLOCK) return;
        Endpoint target = endpoint((BlockHitResult) minecraft.hitResult, minecraft.player);
        if (target == null) return;

        CargoRailPlacementPath path = hasCapacity(start.pos) && hasCapacity(target.pos)
            ? CargoRailPlacementPath.solve(start.pos, start.axis, start.face,
                target.pos, target.axis, target.face)
            : null;
        CargoRailPlacementPath.Validation validation = path == null
            ? CargoRailPlacementPath.Validation.INVALID
            : path.validate(minecraft.level, start.pos, target.pos);
        float red = validation == CargoRailPlacementPath.Validation.VALID ? 0.15F : 1.0F;
        float green = validation == CargoRailPlacementPath.Validation.INVALID ? 0.15F : 0.85F;
        float blue = 0.15F;

        PoseStack poseStack = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);
        VertexConsumer consumer = minecraft.renderBuffers().bufferSource().getBuffer(RenderType.debugFilledBox());
        if (path == null) {
            CargoRailRenderer.renderLine(poseStack, consumer,
                CargoRailPlacementPath.nodeAnchor(start.pos, start.face),
                CargoRailPlacementPath.nodeAnchor(target.pos, target.face),
                red, green, blue, 0.92F);
        } else {
            CargoRailRenderer.renderPath(poseStack, consumer, path.startPoint(), path.endPoint(),
                path.arc(), red, green, blue, 0.92F);
        }
        poseStack.popPose();
    }

    private static Endpoint endpoint(BlockHitResult hit, net.minecraft.world.entity.player.Player player) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return null;
        BlockPos hitPos = hit.getBlockPos();
        BlockState state = minecraft.level.getBlockState(hitPos);
        BlockPos center = railCenter(hitPos, state);
        if (center != null) {
            hitPos = center;
            state = minecraft.level.getBlockState(center);
        }
        if (state.getBlock() instanceof CargoRailBlock) {
            Direction.Axis axis = state.getValue(CargoRailBlock.AXIS);
            return new Endpoint(hitPos.immutable(), axis, state.getValue(CargoRailBlock.FACING));
        }
        return null;
    }

    private static BlockPos railCenter(BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof CargoRailBlock) return pos.immutable();
        if (state.getBlock() instanceof CargoRailSideBlock) return CargoRailSideBlock.center(pos, state);
        return null;
    }

    private static boolean hasCapacity(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level != null
            && minecraft.level.getBlockEntity(pos) instanceof CargoRailBlockEntity rail
            && rail.canAcceptPath();
    }

    private static void cancelVanillaUse(PlayerInteractEvent.RightClickBlock event) {
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private static void cancel(boolean notify) {
        start = null;
        selectedLevel = null;
        Minecraft minecraft = Minecraft.getInstance();
        if (notify && minecraft.player != null) {
            minecraft.player.displayClientMessage(Component.translatable("message.cargoverse.rail.cancelled"), true);
        }
    }

    private record Endpoint(BlockPos pos, Direction.Axis axis, Direction face) {}
}
