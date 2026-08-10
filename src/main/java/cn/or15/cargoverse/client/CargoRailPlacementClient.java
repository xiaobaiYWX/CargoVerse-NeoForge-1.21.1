package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.CargoRailBlock;
import cn.or15.cargoverse.block.CargoRailSideBlock;
import cn.or15.cargoverse.blockentity.CargoRailBlockEntity;
import cn.or15.cargoverse.network.PlaceCargoRailPathPacket;
import cn.or15.cargoverse.rail.CargoRailPlacementPath;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.registry.ModBlocks;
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
import net.minecraft.world.entity.player.Player;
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

@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class CargoRailPlacementClient {
    private static Endpoint start;
    private static Object selectedLevel;
    private static int reasonRefresh;
    private static boolean reasonVisible;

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

        Endpoint clicked = existingEndpoint(event.getHitVec());
        if (start == null) {
            if (clicked == null) return;
            if (!hasCapacity(clicked.pos)) return;
            start = clicked;
            selectedLevel = event.getLevel();
            event.getEntity().displayClientMessage(Component.translatable("message.cargoverse.rail.start_selected"), true);
            return;
        }

        Preview preview = evaluate(event.getHitVec(), event.getEntity());
        if (preview != null && preview.validation == CargoRailPlacementPath.Validation.VALID) {
            clicked = preview.target;
            PacketDistributor.sendToServer(new PlaceCargoRailPathPacket(start.pos, start.axis, start.face,
                clicked.pos, clicked.axis, clicked.face, !clicked.existing));
            cancel(false);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (start != null && (minecraft.player == null || minecraft.level == null
            || minecraft.level != selectedLevel
            || !minecraft.player.getMainHandItem().is(ModItems.CARGO_RAIL.get()))) cancel(false);
        if (start != null && minecraft.player != null && minecraft.hitResult instanceof BlockHitResult hit) {
            Preview preview = evaluate(hit, minecraft.player);
            if (preview != null && preview.reason != null && reasonRefresh-- <= 0) {
                minecraft.player.displayClientMessage(preview.reason, true);
                reasonRefresh = 8;
                reasonVisible = true;
            } else if ((preview == null || preview.reason == null) && reasonVisible) {
                minecraft.player.displayClientMessage(Component.empty(), true);
                reasonVisible = false;
                reasonRefresh = 0;
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (start == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || minecraft.hitResult == null
            || minecraft.hitResult.getType() != HitResult.Type.BLOCK) return;
        Preview preview = evaluate((BlockHitResult) minecraft.hitResult, minecraft.player);
        if (preview == null) return;
        Endpoint target = preview.target;
        CargoRailPlacementPath path = preview.path;
        CargoRailPlacementPath.Validation validation = preview.validation;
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

    private static Preview evaluate(BlockHitResult hit, Player player) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || start == null) return null;
        Endpoint target = existingEndpoint(hit);
        if (target == null) target = plannedEndpoint(hit);
        if (target == null) return null;
        if (!hasCapacity(start.pos) || (target.existing && !hasCapacity(target.pos))) {
            return new Preview(target, null, CargoRailPlacementPath.Validation.INVALID,
                Component.translatable("message.cargoverse.rail.node_full"));
        }
        CargoRailPlacementPath path = CargoRailPlacementPath.solve(start.pos, start.axis, start.face,
            target.pos, target.axis, target.face);
        if (path == null) return new Preview(target, null, CargoRailPlacementPath.Validation.INVALID,
            Component.translatable("message.cargoverse.rail.invalid_path"));
        if (!target.existing) {
            if (!player.isCreative() && !hasNodeItem(player)) {
                return new Preview(target, path, CargoRailPlacementPath.Validation.INVALID,
                    Component.translatable("message.cargoverse.rail.missing_node"));
            }
            BlockState state = plannedState(target);
            if (!CargoRailBlock.canPlaceCompleteNode(minecraft.level, target.pos, state)) {
                return new Preview(target, path, CargoRailPlacementPath.Validation.INVALID,
                    Component.translatable("message.cargoverse.rail.node_obstructed"));
            }
        }
        CargoRailPlacementPath.Validation validation = path.validate(minecraft.level, start.pos, target.pos, !target.existing);
        Component reason = switch (validation) {
            case VALID -> null;
            case OBSTRUCTED -> Component.translatable("message.cargoverse.rail.obstructed");
            case INVALID -> Component.translatable("message.cargoverse.rail.invalid_path");
        };
        return new Preview(target, path, validation, reason);
    }

    private static Endpoint plannedEndpoint(BlockHitResult hit) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return null;
        BlockPos pos = hit.getBlockPos().relative(hit.getDirection());
        Direction face = hit.getDirection();
        Endpoint best = null;
        double bestLength = Double.MAX_VALUE;
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis == face.getAxis()) continue;
            Endpoint candidate = new Endpoint(pos.immutable(), axis, face, false);
            CargoRailPlacementPath path = CargoRailPlacementPath.solve(start.pos, start.axis, start.face,
                candidate.pos, candidate.axis, candidate.face);
            if (path != null && path.length() < bestLength) {
                best = candidate;
                bestLength = path.length();
            }
        }
        return best != null ? best : new Endpoint(pos.immutable(), face.getAxis() == Direction.Axis.X
            ? Direction.Axis.Z : Direction.Axis.X, face, false);
    }

    private static Endpoint existingEndpoint(BlockHitResult hit) {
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
            return new Endpoint(hitPos.immutable(), axis, state.getValue(CargoRailBlock.FACING), true);
        }
        return null;
    }

    private static BlockState plannedState(Endpoint endpoint) {
        return ModBlocks.CARGO_RAIL.get().defaultBlockState()
            .setValue(CargoRailBlock.AXIS, endpoint.axis)
            .setValue(CargoRailBlock.FACING, endpoint.face)
            .setValue(CargoRailBlock.POWERED, false);
    }

    private static boolean hasNodeItem(Player player) {
        return player.getInventory().items.stream().anyMatch(stack -> stack.is(ModItems.CARGO_RAIL_NODE.get()));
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
        reasonRefresh = 0;
        Minecraft minecraft = Minecraft.getInstance();
        if (reasonVisible && minecraft.player != null) {
            minecraft.player.displayClientMessage(Component.empty(), true);
        }
        reasonVisible = false;
        if (notify && minecraft.player != null) {
            minecraft.player.displayClientMessage(Component.translatable("message.cargoverse.rail.cancelled"), true);
        }
    }

    private record Endpoint(BlockPos pos, Direction.Axis axis, Direction face, boolean existing) {}
    private record Preview(Endpoint target, CargoRailPlacementPath path,
                           CargoRailPlacementPath.Validation validation, Component reason) {}
}
