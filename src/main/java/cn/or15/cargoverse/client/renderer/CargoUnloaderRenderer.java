package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.CargoUnloaderBlock;
import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.terminal.CargoUnloaderDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiLargeButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.slider.WorldUiSliderComponentRenderer;
import cn.or15.cargoverse.client.worldui.terminal.CargoUnloaderViewState;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderWorldUi;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Renders the authored unloader model once from its controller block. */
public final class CargoUnloaderRenderer
    implements BlockEntityRenderer<CargoUnloaderBlockEntity> {
    private static final PartialModel MODEL =
        ModPartialModels.block("cargo_unloader/complete");
    private static final CargoUnloaderDisplay DISPLAY =
        new CargoUnloaderDisplay();
    private final Font font;

    public CargoUnloaderRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(CargoUnloaderBlockEntity unloader, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        BlockState state = unloader.getBlockState();
        if (!(state.getBlock() instanceof CargoUnloaderBlock)
            || state.getValue(CargoUnloaderBlock.PART)
                != CargoUnloaderBlock.Part.CONTROLLER) return;
        WorldUiTargetSnapshot target = unloader.worldUiTargetSnapshot();
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(
            state.getValue(CargoUnloaderBlock.FACING))));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        CachedBuffers.partial(MODEL, state).light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();

        if (unloader.getLevel() instanceof ClientLevel clientLevel) {
            renderControls(unloader, clientLevel, state, target, poseStack,
                buffers, packedLight);
        }

        WorldUiWorldRenderer.render(target,
            new CargoUnloaderViewState(unloader.uiRevision(),
                unloader.hasTradePointBinding(), unloader.display(),
                unloader.getBlockPos().asLong()), partialTick, poseStack, buffers,
            this.font, Vec3.atLowerCornerOf(unloader.getBlockPos()), packedLight,
            packedOverlay);
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(
            CargoUnloaderWorldUi.DEFINITION_ID, CargoUnloaderViewState.class,
            CargoUnloaderRenderer::renderCanvas);
    }

    private static void renderCanvas(WorldUiRenderContext context,
                                     CargoUnloaderViewState state) {
        DISPLAY.render(context, state);
    }

    private void renderControls(CargoUnloaderBlockEntity unloader,
                                ClientLevel level, BlockState state,
                                WorldUiTargetSnapshot target,
                                PoseStack poseStack, MultiBufferSource buffers,
                                int packedLight) {
        Vec3 renderOrigin = Vec3.atLowerCornerOf(unloader.getBlockPos());
        WorldUiSliderComponentRenderer.renderPlaced(
            CargoUnloaderWorldUi.AMOUNT_SLIDER, unloader.requestedUnits(),
            target.requireSurface(CargoUnloaderWorldUi.AMOUNT_SLIDER.sliderId()),
            renderOrigin, state, poseStack, buffers, this.font, packedLight);
        renderSmallButton(unloader, level, state, target, poseStack, buffers,
            packedLight, CargoUnloaderWorldUi.PREVIOUS_CONTAINER_BUTTON,
            renderOrigin);
        renderSmallButton(unloader, level, state, target, poseStack, buffers,
            packedLight, CargoUnloaderWorldUi.NEXT_CONTAINER_BUTTON,
            renderOrigin);
        WorldUiLargeButtonComponentRenderer.renderPlaced(
            CargoUnloaderWorldUi.UNLOAD_BUTTON,
            target.requireSurface(CargoUnloaderWorldUi.UNLOAD_BUTTON.buttonId()),
            renderOrigin, level, CargoUnloaderWorldUi.DEFINITION_ID,
            unloader.getBlockPos(), state, poseStack, buffers, this.font,
            packedLight);
    }

    private static void renderSmallButton(
        CargoUnloaderBlockEntity unloader, ClientLevel level,
        BlockState state, WorldUiTargetSnapshot target, PoseStack poseStack,
        MultiBufferSource buffers, int packedLight,
        cn.or15.cargoverse.worldui.button.WorldUiButtonInstance button,
        Vec3 renderOrigin) {
        WorldUiButtonComponentRenderer.renderPlaced(button,
            target.requireSurface(button.buttonId()), renderOrigin, level,
            CargoUnloaderWorldUi.DEFINITION_ID, unloader.getBlockPos(), state,
            poseStack, buffers, packedLight);
    }

    @Override
    public AABB getRenderBoundingBox(CargoUnloaderBlockEntity unloader) {
        BlockState state = unloader.getBlockState();
        Direction facing = state.hasProperty(CargoUnloaderBlock.FACING)
            ? state.getValue(CargoUnloaderBlock.FACING) : Direction.NORTH;
        BlockPos controller = unloader.getBlockPos();
        AABB bounds = new AABB(controller);
        for (CargoUnloaderBlock.Part part : CargoUnloaderBlock.Part.values()) {
            bounds = bounds.minmax(new AABB(part.position(controller, facing)));
        }
        return bounds.inflate(0.125D);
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
