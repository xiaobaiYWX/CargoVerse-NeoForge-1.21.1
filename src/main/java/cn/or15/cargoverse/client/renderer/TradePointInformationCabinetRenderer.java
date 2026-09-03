package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.TradePointInformationCabinetBlock;
import cn.or15.cargoverse.blockentity.TradePointInformationCabinetBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.terminal.TradePointInformationCabinetDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.terminal.TradePointInformationCabinetViewState;
import cn.or15.cargoverse.worldui.terminal.TradePointInformationCabinetWorldUi;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Draws the complete 3 x 2 information cabinet from its controller cell. */
public final class TradePointInformationCabinetRenderer
    implements BlockEntityRenderer<TradePointInformationCabinetBlockEntity> {
    private static final PartialModel MODEL =
        ModPartialModels.block("trade_point_information_cabinet/complete");
    private static final TradePointInformationCabinetDisplay DISPLAY =
        new TradePointInformationCabinetDisplay();
    private final Font font;

    public TradePointInformationCabinetRenderer(
        BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(TradePointInformationCabinetBlockEntity cabinet,
                       float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight,
                       int packedOverlay) {
        BlockState state = cabinet.getBlockState();
        if (!(state.getBlock() instanceof TradePointInformationCabinetBlock)
            || state.getValue(TradePointInformationCabinetBlock.PART)
                != TradePointInformationCabinetBlock.Part.CONTROLLER) return;

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(
            state.getValue(TradePointInformationCabinetBlock.FACING))));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        CachedBuffers.partial(MODEL, state)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();

        WorldUiWorldRenderer.render(cabinet.worldUiTargetSnapshot(),
            new TradePointInformationCabinetViewState(cabinet.uiRevision(),
                cabinet.hasTradePointDefinition(),
                cabinet.tradePointDisplayName(), cabinet.prosperityLevel(), cabinet.activity(),
                cabinet.activityDelta(), cabinet.currentDayTradeValue(),
                cabinet.remainingTicks(), cabinet.getBlockPos().asLong()),
            partialTick, poseStack, buffers, this.font,
            net.minecraft.world.phys.Vec3.atLowerCornerOf(cabinet.getBlockPos()),
            packedLight, packedOverlay);
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(
            TradePointInformationCabinetWorldUi.DEFINITION_ID,
            TradePointInformationCabinetViewState.class,
            TradePointInformationCabinetRenderer::renderCanvas);
    }

    private static void renderCanvas(WorldUiRenderContext context,
                                     TradePointInformationCabinetViewState state) {
        DISPLAY.render(context, state);
    }

    @Override
    public AABB getRenderBoundingBox(TradePointInformationCabinetBlockEntity cabinet) {
        BlockState state = cabinet.getBlockState();
        Direction facing = state.hasProperty(TradePointInformationCabinetBlock.FACING)
            ? state.getValue(TradePointInformationCabinetBlock.FACING)
            : Direction.NORTH;
        BlockPos controller = cabinet.getBlockPos();
        int minX = controller.getX();
        int minY = controller.getY();
        int minZ = controller.getZ();
        int maxX = minX;
        int maxY = minY;
        int maxZ = minZ;
        for (TradePointInformationCabinetBlock.Part part
            : TradePointInformationCabinetBlock.Part.values()) {
            BlockPos pos = part.position(controller, facing);
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        return new AABB(minX, minY, minZ, maxX + 1.0D, maxY + 1.0D,
            maxZ + 1.0D).inflate(0.125D);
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
