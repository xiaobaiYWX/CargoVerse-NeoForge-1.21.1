package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.HeavyDockingOrientation;
import cn.or15.cargoverse.block.RotaryDockingConnectorBlock;
import cn.or15.cargoverse.blockentity.RotaryDockingConnectorBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Renders every heavy-interface part in one authoritative local coordinate frame. */
public final class HeavyDockingInterfaceRenderer
    extends KineticBlockEntityRenderer<RotaryDockingConnectorBlockEntity> {
    private static final PartialModel MAIN = ModPartialModels.block("heavy_docking");
    private static final PartialModel PART = ModPartialModels.block("heavy_docking_interface_part");
    private static final PartialModel ROD = ModPartialModels.block("heavy_docking/connector_rod");
    private static final float ROD_STROKE = 9.0F / 16.0F;

    public HeavyDockingInterfaceRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(RotaryDockingConnectorBlockEntity blockEntity, float partialTick,
                              PoseStack poseStack, MultiBufferSource buffers,
                              int packedLight, int packedOverlay) {
        BlockState state = blockEntity.getBlockState();
        if (!blockEntity.hasController() || !(state.getBlock() instanceof RotaryDockingConnectorBlock)) return;
        Direction forward = state.getValue(RotaryDockingConnectorBlock.FACING);
        Direction up = state.getValue(RotaryDockingConnectorBlock.MOUNT_FACE);
        VertexConsumer solid = buffers.getBuffer(RenderType.solid());

        poseStack.pushPose();
        rotateLocalFrame(poseStack, forward, up);
        renderPartial(MAIN, state, poseStack, solid, packedLight);
        poseStack.translate(1.0D, 0.0D, 0.0D);
        renderPartial(PART, state, poseStack, solid, packedLight);
        poseStack.translate(-1.0D, 0.0D, 0.0D);
        renderRod(blockEntity, state, partialTick, poseStack, solid, packedLight);
        poseStack.popPose();
        renderGear(blockEntity, state, forward, up, poseStack, solid, packedLight);
    }

    private static void renderPartial(PartialModel model, BlockState state, PoseStack poseStack,
                                      VertexConsumer consumer, int light) {
        CachedBuffers.partial(model, state).light(light).renderInto(poseStack, consumer);
    }

    private static void renderRod(RotaryDockingConnectorBlockEntity blockEntity, BlockState state,
                                  float partialTick, PoseStack poseStack,
                                  VertexConsumer consumer, int light) {
        poseStack.pushPose();
        float unlockedOffset = 1.0F - blockEntity.renderedEngagementProgress(partialTick);
        poseStack.translate(-ROD_STROKE * unlockedOffset, 0.0D, 0.0D);
        renderPartial(ROD, state, poseStack, consumer, light);
        poseStack.popPose();
    }

    private static void renderGear(RotaryDockingConnectorBlockEntity blockEntity,
                                   BlockState state, Direction forward, Direction up,
                                   PoseStack poseStack,
                                   VertexConsumer consumer, int light) {
        Direction.Axis axis = HeavyDockingOrientation.modelRight(forward, up).getAxis();
        Direction axisDirection = Direction.fromAxisAndDirection(
            axis, Direction.AxisDirection.POSITIVE);
        SuperByteBuffer gear = CachedBuffers.partialFacingVertical(
            AllPartialModels.SHAFTLESS_COGWHEEL, state, axisDirection);
        float angle = getAngleForBe(blockEntity, blockEntity.getBlockPos(), axis);
        kineticRotationTransform(gear, blockEntity, axis, angle, light);
        gear.renderInto(poseStack, consumer);
    }

    static void rotateLocalFrame(PoseStack poseStack, Direction forward, Direction up) {
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.mulPose(HeavyDockingOrientation.rotation(forward, up));
        poseStack.translate(-0.5D, -0.5D, -0.5D);
    }

    @Override
    public AABB getRenderBoundingBox(RotaryDockingConnectorBlockEntity blockEntity) {
        Direction side = RotaryDockingConnectorBlock.modelRight(blockEntity.getBlockState());
        return new AABB(blockEntity.getBlockPos())
            .expandTowards(side.getStepX(), side.getStepY(), side.getStepZ())
            .inflate(0.125D);
    }
}
