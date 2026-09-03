package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.WarehouseInformationCabinetBlock;
import cn.or15.cargoverse.blockentity.WarehouseInformationCabinetBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.terminal.WarehouseInformationCabinetDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.terminal.WarehouseInformationCabinetViewState;
import cn.or15.cargoverse.worldui.terminal.WarehouseInformationCabinetWorldUi;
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

/** Draws the complete three-by-two warehouse cabinet from its controller cell. */
public final class WarehouseInformationCabinetRenderer
    implements BlockEntityRenderer<WarehouseInformationCabinetBlockEntity> {
    private static final PartialModel BODY =
        ModPartialModels.block("warehouse_information_cabinet/body");
    private static final WarehouseInformationCabinetDisplay DISPLAY =
        new WarehouseInformationCabinetDisplay();
    private final Font font;

    public WarehouseInformationCabinetRenderer(
        BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(WarehouseInformationCabinetBlockEntity cabinet,
                       float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight,
                       int packedOverlay) {
        BlockState state = cabinet.getBlockState();
        if (!(state.getBlock() instanceof WarehouseInformationCabinetBlock)
            || state.getValue(WarehouseInformationCabinetBlock.PART)
                != WarehouseInformationCabinetBlock.Part.CONTROLLER) return;
        var target = cabinet.worldUiTargetSnapshot();
        Vec3 renderOrigin = Vec3.atLowerCornerOf(cabinet.getBlockPos());

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(
            state.getValue(WarehouseInformationCabinetBlock.FACING))));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        CachedBuffers.partial(BODY, state)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();

        if (cabinet.getLevel() instanceof ClientLevel clientLevel) {
            for (var button
                : WarehouseInformationCabinetWorldUi.PHYSICAL_BUTTONS) {
                WorldUiButtonComponentRenderer.renderPlaced(button,
                    target.requireSurface(button.buttonId()), renderOrigin,
                    clientLevel,
                    WarehouseInformationCabinetWorldUi.DEFINITION_ID,
                    cabinet.getBlockPos(), state, poseStack, buffers, packedLight);
            }
        }

        WorldUiWorldRenderer.render(target,
            new WarehouseInformationCabinetViewState(cabinet.uiRevision(),
                cabinet.hasTradePointBinding(), cabinet.inputEntries(),
                cabinet.outputEntries(),
                cabinet.inputPage(), cabinet.outputPage(),
                cabinet.inputSelected(),
                cabinet.getBlockPos().asLong()),
            partialTick, poseStack, buffers, this.font,
            renderOrigin, packedLight, packedOverlay);
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(
            WarehouseInformationCabinetWorldUi.DEFINITION_ID,
            WarehouseInformationCabinetViewState.class,
            WarehouseInformationCabinetRenderer::renderCanvas);
    }

    private static void renderCanvas(WorldUiRenderContext context,
                                     WarehouseInformationCabinetViewState state) {
        DISPLAY.render(context, state);
    }

    @Override
    public AABB getRenderBoundingBox(WarehouseInformationCabinetBlockEntity cabinet) {
        BlockState state = cabinet.getBlockState();
        Direction facing = state.hasProperty(WarehouseInformationCabinetBlock.FACING)
            ? state.getValue(WarehouseInformationCabinetBlock.FACING)
            : Direction.NORTH;
        BlockPos controller = cabinet.getBlockPos();
        int minX = controller.getX();
        int minY = controller.getY();
        int minZ = controller.getZ();
        int maxX = minX;
        int maxY = minY;
        int maxZ = minZ;
        for (WarehouseInformationCabinetBlock.Part part
            : WarehouseInformationCabinetBlock.Part.values()) {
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
