package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.PlayerTradePointBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.client.gui.terminal.PlayerTradePointDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiLargeButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.terminal.PlayerTradePointViewState;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.terminal.PlayerTradePointWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerTradePointSurfaces;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Renders the live instrument layer over the player trade-point core model. */
public final class PlayerTradePointRenderer
    implements BlockEntityRenderer<PlayerTradePointBlockEntity> {
    private static final PlayerTradePointDisplay DISPLAY =
        new PlayerTradePointDisplay();
    private final Font font;

    public PlayerTradePointRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override public void render(PlayerTradePointBlockEntity core,
                                 float partialTick, PoseStack poseStack,
                                 MultiBufferSource buffers, int packedLight,
                                 int packedOverlay) {
        BlockState state = core.getBlockState();
        if (!(state.getBlock() instanceof PlayerTradePointBlock)
            || state.getValue(PlayerTradePointBlock.PART)
                != PlayerTradePointBlock.Part.CONTROLLER) return;
        WorldUiTargetSnapshot target = core.worldUiTargetSnapshot();
        Vec3 origin = Vec3.atLowerCornerOf(core.getBlockPos());
        if (core.hasSettlementUnit()) {
            renderSettlementUnit(core, state, poseStack, buffers, packedLight, packedOverlay);
        }
        if (core.getLevel() instanceof ClientLevel level) {
            WorldUiButtonComponentRenderer.renderPlaced(
                PlayerTradePointWorldUi.EJECT, target.requireSurface(PlayerTradePointWorldUi.EJECT.buttonId()),
                origin, level, PlayerTradePointWorldUi.DEFINITION_ID, core.getBlockPos(), state,
                poseStack, buffers, packedLight);
            for (var button : PlayerTradePointWorldUi.LARGE_BUTTONS) {
                renderButton(button, core, level, state, target, origin,
                    poseStack, buffers, packedLight);
            }
        }
        WorldUiWorldRenderer.render(target, new PlayerTradePointViewState(
            core.uiRevision(), core.ownerDisplayName(), core.walletBalance(),
            core.totalCargoThroughput(), core.totalTradeValue(),
            core.readinessMask(), core.hasOwner(), core.getBlockPos().asLong()),
            partialTick, poseStack, buffers, font, origin, packedLight,
            packedOverlay);
    }

    private static void renderSettlementUnit(PlayerTradePointBlockEntity core,
                                             BlockState state,
                                             PoseStack poseStack,
                                             MultiBufferSource buffers,
                                             int packedLight,
                                             int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(
            state.getValue(PlayerTradePointBlock.FACING))));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        // ItemRenderer centers models around (8,8,8). This anchor preserves the
        // socket's authored position, with the item's bottom at Y=15px.
        // NONE avoids applying the item-frame/hand display offsets to the dock.
        Vec3 center = PlayerTradePointSurfaces.settlementItemCenter().scale(1.0D / 16.0D);
        poseStack.translate(center.x, center.y, center.z);
        Minecraft.getInstance().getItemRenderer().renderStatic(
            core.settlementUnitForDisplay(), ItemDisplayContext.NONE,
            packedLight, packedOverlay, poseStack, buffers, core.getLevel(),
            core.getBlockPos().hashCode());
        poseStack.popPose();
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

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(
            PlayerTradePointWorldUi.DEFINITION_ID,
            PlayerTradePointViewState.class,
            PlayerTradePointRenderer::renderCanvas);
    }

    private static void renderCanvas(WorldUiRenderContext context,
                                     PlayerTradePointViewState state) {
        DISPLAY.render(context, state);
    }

    private void renderButton(
        cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance button,
        PlayerTradePointBlockEntity core, ClientLevel level, BlockState state,
        WorldUiTargetSnapshot target, Vec3 origin, PoseStack poseStack,
        MultiBufferSource buffers, int packedLight) {
        WorldUiLargeButtonComponentRenderer.renderPlaced(button,
            target.requireSurface(button.buttonId()), origin, level,
            PlayerTradePointWorldUi.DEFINITION_ID, core.getBlockPos(), state,
            poseStack, buffers, font, packedLight);
    }

    @Override public AABB getRenderBoundingBox(PlayerTradePointBlockEntity core) {
        BlockState state = core.getBlockState();
        Direction facing = state.hasProperty(PlayerTradePointBlock.FACING)
            ? state.getValue(PlayerTradePointBlock.FACING) : Direction.NORTH;
        AABB bounds = new AABB(core.getBlockPos());
        for (PlayerTradePointBlock.Part part : PlayerTradePointBlock.Part.values()) {
            bounds = bounds.minmax(new AABB(part.position(core.getBlockPos(), facing)));
        }
        return bounds.inflate(0.25D);
    }
}
