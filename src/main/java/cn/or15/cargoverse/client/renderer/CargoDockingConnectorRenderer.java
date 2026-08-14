package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import cn.or15.cargoverse.block.CargoDockingConnectorTransform;
import cn.or15.cargoverse.block.CargoDockingPortBlock;
import cn.or15.cargoverse.blockentity.CargoDockingPortBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class CargoDockingConnectorRenderer implements BlockEntityRenderer<CargoDockingPortBlockEntity> {
    private static final PartialModel CONNECTOR_LOCK =
        ModPartialModels.block("cargo_docking_connector/connector_lock");
    private static final PartialModel[] HANDLES = {
        ModPartialModels.block("cargo_docking_connector/handle_0"),
        ModPartialModels.block("cargo_docking_connector/handle_1"),
        ModPartialModels.block("cargo_docking_connector/handle_2"),
        ModPartialModels.block("cargo_docking_connector/handle_3")
    };
    private static final PartialModel[] PORT_GRAPPLES = {
        ModPartialModels.block("cargo_docking_port/grapple_0"),
        ModPartialModels.block("cargo_docking_port/grapple_1"),
        ModPartialModels.block("cargo_docking_port/grapple_2"),
        ModPartialModels.block("cargo_docking_port/grapple_3")
    };
    private static final double[][] HANDLE_PIVOTS = {
        {8.0D / 16.0D, 8.0D / 16.0D, 1.0D / 16.0D},
        {8.0D / 16.0D, 8.0D / 16.0D, 15.0D / 16.0D},
        {15.0D / 16.0D, 8.0D / 16.0D, 8.0D / 16.0D},
        {1.0D / 16.0D, 8.0D / 16.0D, 8.0D / 16.0D}
    };
    private static final double[][] PORT_GRAPPLE_PIVOTS = {
        {8.0D / 16.0D, 0.0D, 2.0D / 16.0D},
        {14.0D / 16.0D, 0.0D, 8.0D / 16.0D},
        {2.0D / 16.0D, 0.0D, 8.0D / 16.0D},
        {8.0D / 16.0D, 0.0D, 14.0D / 16.0D}
    };
    private static final float DISPLAY_ITEM_SCALE = 0.35F;
    private static final double SLOT_OUTLINE_RADIUS = 2.15D / 16.0D;

    public CargoDockingConnectorRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(CargoDockingPortBlockEntity connector, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (connector.getBlockState().getBlock() instanceof CargoDockingConnectorBlock) {
            renderConnectorLock(connector, partialTick, poseStack, buffer, packedLight);
            renderHandles(connector, partialTick, poseStack, buffer, packedLight);
            renderSlot(connector, true, poseStack, buffer, packedLight, packedOverlay);
            renderSlot(connector, false, poseStack, buffer, packedLight, packedOverlay);
            renderHoveredSlot(connector, poseStack, buffer);
        } else if (connector.getBlockState().getBlock() instanceof CargoDockingPortBlock) {
            renderPortGrapples(connector, partialTick, poseStack, buffer, packedLight);
        }
    }

    private static void renderConnectorLock(CargoDockingPortBlockEntity connector, float partialTick,
                                            PoseStack poseStack, MultiBufferSource buffers,
                                            int packedLight) {
        VertexConsumer solid = buffers.getBuffer(RenderType.solid());
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.mulPose(CargoDockingConnectorTransform.rotation(connector.getFacing()));
        poseStack.translate(-0.5D, -0.5D, -0.5D);
        poseStack.translate(0.0D, connector.renderedLockOffset(partialTick), 0.0D);
        CachedBuffers.partial(CONNECTOR_LOCK, connector.getBlockState())
            .light(packedLight)
            .renderInto(poseStack, solid);
        poseStack.popPose();
    }

    private static void renderHandles(CargoDockingPortBlockEntity connector, float partialTick,
                                      PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        VertexConsumer solid = buffers.getBuffer(RenderType.solid());
        float magnitude = connector.renderedHandleAngle(partialTick);
        for (int index = 0; index < HANDLES.length; index++) {
            double[] pivot = HANDLE_PIVOTS[index];
            float angle = (index == 0 || index == 2) ? -magnitude : magnitude;
            poseStack.pushPose();
            applyFacingTransform(connector, poseStack);
            poseStack.translate(pivot[0], pivot[1], pivot[2]);
            poseStack.mulPose(index < 2
                ? Axis.XP.rotationDegrees(angle)
                : Axis.ZP.rotationDegrees(angle));
            poseStack.translate(-pivot[0], -pivot[1], -pivot[2]);
            CachedBuffers.partial(HANDLES[index], connector.getBlockState())
                .light(packedLight)
                .renderInto(poseStack, solid);
            poseStack.popPose();
        }
    }

    private static void renderPortGrapples(CargoDockingPortBlockEntity port, float partialTick,
                                           PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        VertexConsumer solid = buffers.getBuffer(RenderType.solid());
        float magnitude = port.renderedPortGrappleAngle(partialTick);
        for (int index = 0; index < PORT_GRAPPLES.length; index++) {
            double[] pivot = PORT_GRAPPLE_PIVOTS[index];
            float angle = index < 2 ? -magnitude : magnitude;
            poseStack.pushPose();
            applyFacingTransform(port, poseStack);
            poseStack.translate(pivot[0], pivot[1], pivot[2]);
            poseStack.mulPose(index == 0 || index == 3
                ? Axis.XP.rotationDegrees(angle)
                : Axis.ZP.rotationDegrees(angle));
            poseStack.translate(-pivot[0], -pivot[1], -pivot[2]);
            CachedBuffers.partial(PORT_GRAPPLES[index], port.getBlockState())
                .light(packedLight)
                .renderInto(poseStack, solid);
            poseStack.popPose();
        }
    }

    private static void applyFacingTransform(CargoDockingPortBlockEntity connector, PoseStack poseStack) {
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.mulPose(CargoDockingConnectorTransform.rotation(connector.getFacing()));
        poseStack.translate(-0.5D, -0.5D, -0.5D);
    }

    private static void renderSlot(CargoDockingPortBlockEntity connector, boolean first, PoseStack poseStack,
                                   MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ItemStack stack = connector.getDockingGroupItem(first);
        if (stack.isEmpty()) return;

        for (int side = 0; side < CargoDockingConnectorTransform.SIDE_SLOT_FACE_COUNT; side++) {
            renderSlotFace(connector, first, side, stack, poseStack, buffer, packedLight, packedOverlay);
        }
    }

    private static void renderSlotFace(CargoDockingPortBlockEntity connector, boolean first, int side,
                                       ItemStack stack, PoseStack poseStack, MultiBufferSource buffer,
                                       int packedLight, int packedOverlay) {
        poseStack.pushPose();
        net.minecraft.world.phys.Vec3 canonicalPosition =
            CargoDockingConnectorTransform.canonicalSlotPosition(first);
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.mulPose(CargoDockingConnectorTransform.rotation(connector.getFacing()));
        poseStack.mulPose(Axis.YP.rotationDegrees(side * 90.0F));
        poseStack.translate(
            canonicalPosition.x - 0.5D,
            canonicalPosition.y - 0.5D,
            canonicalPosition.z - 0.5D
        );
        // Constant model-space orientation; the facing rotation above moves both
        // the slot and the item together.
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.scale(DISPLAY_ITEM_SCALE, DISPLAY_ITEM_SCALE, DISPLAY_ITEM_SCALE);
        Minecraft.getInstance().getItemRenderer().renderStatic(
            stack, ItemDisplayContext.FIXED, packedLight, packedOverlay,
            poseStack, buffer, connector.getLevel(), connector.getBlockPos().hashCode()
        );
        poseStack.popPose();
    }

    private static void renderHoveredSlot(CargoDockingPortBlockEntity connector, PoseStack poseStack,
                                          MultiBufferSource buffer) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.hitResult instanceof BlockHitResult hit)
            || hit.getType() != HitResult.Type.BLOCK
            || !hit.getBlockPos().equals(connector.getBlockPos())) {
            return;
        }

        int slot = connector.getDockingGroupSlot(hit.getLocation());
        if (slot < 0) return;
        boolean first = slot == 0;
        int side = connector.getDockingGroupSlotSide(hit.getLocation(), first);
        if (side < 0) return;

        net.minecraft.world.phys.Vec3 canonicalPosition =
            CargoDockingConnectorTransform.canonicalSlotPosition(first);
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.mulPose(CargoDockingConnectorTransform.rotation(connector.getFacing()));
        poseStack.mulPose(Axis.YP.rotationDegrees(side * 90.0F));
        poseStack.translate(
            canonicalPosition.x - 0.5D,
            canonicalPosition.y - 0.5D,
            canonicalPosition.z - 0.5D - 0.01D
        );
        VertexConsumer lines = buffer.getBuffer(RenderType.lines());
        LevelRenderer.renderLineBox(poseStack, lines, new AABB(
            -SLOT_OUTLINE_RADIUS, -SLOT_OUTLINE_RADIUS, -0.001D,
            SLOT_OUTLINE_RADIUS, SLOT_OUTLINE_RADIUS, 0.001D
        ), 1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(CargoDockingPortBlockEntity connector) {
        var facing = connector.getFacing();
        return new AABB(connector.getBlockPos())
            .expandTowards(facing.getStepX(), facing.getStepY(), facing.getStepZ())
            .inflate(0.5D);
    }
}
