package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.SpecialOrderTerminalBlock;
import cn.or15.cargoverse.blockentity.SpecialOrderTerminalBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.terminal.SpecialOrderDeliveryTerminalDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiLargeButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.terminal.SpecialOrderDeliveryTerminalViewState;
import cn.or15.cargoverse.worldui.terminal.SpecialOrderDeliveryTerminalSurfaces;
import cn.or15.cargoverse.worldui.terminal.SpecialOrderDeliveryTerminalWorldUi;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Renders the complete delivery console, its physical buttons and microfiche. */
public final class SpecialOrderDeliveryTerminalRenderer
    implements BlockEntityRenderer<SpecialOrderTerminalBlockEntity> {
    private static final PartialModel BODY =
        ModPartialModels.block("special_order_delivery_terminal/body");
    private static final SpecialOrderDeliveryTerminalDisplay DISPLAY =
        new SpecialOrderDeliveryTerminalDisplay();
    private final Font font;

    public SpecialOrderDeliveryTerminalRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(SpecialOrderTerminalBlockEntity terminal, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        BlockState state = terminal.getBlockState();
        if (!(state.getBlock() instanceof SpecialOrderTerminalBlock)
            || state.getValue(SpecialOrderTerminalBlock.PART)
                != SpecialOrderTerminalBlock.Part.CONTROLLER) return;
        Direction facing = state.getValue(SpecialOrderTerminalBlock.FACING);
        Vec3 renderOrigin = Vec3.atLowerCornerOf(terminal.getBlockPos());

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(facing)));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        CachedBuffers.partial(BODY, state).light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();

        if (terminal.getLevel() instanceof ClientLevel clientLevel) {
            var anchors = SpecialOrderDeliveryTerminalSurfaces.buttons(
                terminal.getBlockPos(), facing);
            WorldUiButtonComponentRenderer.renderPlaced(
                SpecialOrderDeliveryTerminalWorldUi.PREVIOUS, anchors.get(0), renderOrigin,
                clientLevel, SpecialOrderDeliveryTerminalWorldUi.DEFINITION_ID,
                terminal.getBlockPos(), state, poseStack, buffers, packedLight);
            WorldUiButtonComponentRenderer.renderPlaced(
                SpecialOrderDeliveryTerminalWorldUi.NEXT, anchors.get(1), renderOrigin,
                clientLevel, SpecialOrderDeliveryTerminalWorldUi.DEFINITION_ID,
                terminal.getBlockPos(), state, poseStack, buffers, packedLight);
            WorldUiLargeButtonComponentRenderer.renderPlaced(
                SpecialOrderDeliveryTerminalWorldUi.DELIVER, anchors.get(2), renderOrigin,
                clientLevel, SpecialOrderDeliveryTerminalWorldUi.DEFINITION_ID,
                terminal.getBlockPos(), state, poseStack, buffers, font, packedLight);
        }

        WorldUiWorldRenderer.render(terminal.worldUiTargetSnapshot(),
            new SpecialOrderDeliveryTerminalViewState(terminal.revision(),
                terminal.hasTradePointBinding(), terminal.orders(), terminal.selectedOrder(),
                terminal.getBlockPos().asLong()), partialTick, poseStack, buffers,
            font, renderOrigin, packedLight, packedOverlay);
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(
            SpecialOrderDeliveryTerminalWorldUi.DEFINITION_ID,
            SpecialOrderDeliveryTerminalViewState.class,
            (context, state) -> {
                if (context.surfaceId().equals("main")) DISPLAY.render(context, state);
            });
    }

    @Override
    public AABB getRenderBoundingBox(SpecialOrderTerminalBlockEntity terminal) {
        BlockState state = terminal.getBlockState();
        Direction facing = state.hasProperty(SpecialOrderTerminalBlock.FACING)
            ? state.getValue(SpecialOrderTerminalBlock.FACING) : Direction.NORTH;
        BlockPos controller = terminal.getBlockPos();
        int minX = controller.getX(), minY = controller.getY(), minZ = controller.getZ();
        int maxX = minX, maxY = minY, maxZ = minZ;
        for (SpecialOrderTerminalBlock.Part part : SpecialOrderTerminalBlock.Part.values()) {
            BlockPos pos = part.position(controller, facing);
            minX = Math.min(minX, pos.getX()); minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ()); maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY()); maxZ = Math.max(maxZ, pos.getZ());
        }
        return new AABB(minX, minY, minZ, maxX + 1.0D, maxY + 1.0D, maxZ + 1.0D)
            .inflate(0.125D);
    }

    private static float rotationDegrees(Direction facing) {
        return switch (facing) {
            case NORTH -> 0.0F;
            case EAST -> 270.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };
    }
}
