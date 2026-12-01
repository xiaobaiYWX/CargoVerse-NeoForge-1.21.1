package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.ContainerLoaderBlock;
import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.terminal.CargoSalesDisplay;
import cn.or15.cargoverse.client.gui.instrument.HolographicProjection;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.worldui.terminal.CargoTradeTerminalGeometry;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiLargeButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.slider.WorldUiSliderComponentRenderer;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.terminal.ContainerLoaderViewState;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderWorldUi;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Draws the complete container-loader model from the lower-front controller. */
public final class ContainerLoaderRenderer
    implements BlockEntityRenderer<ContainerLoaderBlockEntity> {
    private static final PartialModel MODEL =
        ModPartialModels.block("container_loader/complete");
    private static final CargoSalesDisplay DISPLAY = new CargoSalesDisplay();
    private static final HolographicProjection HOLOGRAM = new HolographicProjection(InstrumentInfo.localized("container_preview"));
    private final Font font;

    public ContainerLoaderRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(ContainerLoaderBlockEntity loader, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        BlockState state = loader.getBlockState();
        if (!(state.getBlock() instanceof ContainerLoaderBlock)
            || state.getValue(ContainerLoaderBlock.PART)
                != ContainerLoaderBlock.Part.CONTROLLER) return;
        WorldUiTargetSnapshot target = loader.worldUiTargetSnapshot();
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(
            state.getValue(ContainerLoaderBlock.FACING))));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        CachedBuffers.partial(MODEL, state)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();

        if (loader.getLevel() instanceof ClientLevel clientLevel) {
            renderControls(loader, clientLevel, state, target, poseStack,
                buffers, packedLight);
        }

        if(loader.getLevel()!=null)TradeCargoDroneRenderer.render(loader.getBlockPos(),state.getValue(ContainerLoaderBlock.FACING),false,false,loader.boxManufacturer(),
            loader.transferFlight(), DroneRenderTime.atFrame(loader.getLevel().getGameTime(), partialTick),
            state, poseStack, buffers, packedLight);

        WorldUiWorldRenderer.render(target,
            new ContainerLoaderViewState(loader.uiRevision(),
                loader.hasTradePointBinding(), loader.display(),
                loader.getBlockPos().asLong()),
            partialTick, poseStack, buffers, this.font,
            Vec3.atLowerCornerOf(loader.getBlockPos()), packedLight, packedOverlay);
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(
            ContainerLoaderWorldUi.DEFINITION_ID,
            ContainerLoaderViewState.class,
            ContainerLoaderRenderer::renderCanvas);
    }

    private static void renderCanvas(WorldUiRenderContext context,
                                     ContainerLoaderViewState state) {
        DISPLAY.render(context, state);
    }

    private void renderControls(ContainerLoaderBlockEntity loader,
                                ClientLevel level, BlockState state,
                                WorldUiTargetSnapshot target,
                                PoseStack poseStack, MultiBufferSource buffers,
                                int packedLight) {
        Vec3 renderOrigin = Vec3.atLowerCornerOf(loader.getBlockPos());
        WorldUiSliderComponentRenderer.renderPlaced(
            ContainerLoaderWorldUi.AMOUNT_SLIDER, loader.requestedUnits(),
            target.requireSurface(ContainerLoaderWorldUi.AMOUNT_SLIDER.sliderId()),
            renderOrigin, state, poseStack, buffers, this.font, packedLight);
        for (var button : ContainerLoaderWorldUi.PHYSICAL_BUTTONS) {
            WorldUiButtonComponentRenderer.renderPlaced(button,
                target.requireSurface(button.buttonId()), renderOrigin, level,
                ContainerLoaderWorldUi.DEFINITION_ID, loader.getBlockPos(),
                state, poseStack, buffers, packedLight);
        }
        for (var button : ContainerLoaderWorldUi.LARGE_BUTTONS) {
            WorldUiLargeButtonComponentRenderer.renderPlaced(button, target.requireSurface(button.buttonId()),
                renderOrigin, level, ContainerLoaderWorldUi.DEFINITION_ID, loader.getBlockPos(),
                state, poseStack, buffers, this.font, packedLight);
        }
        var preview=loader.preview();
        float scale=preview.isEmpty()?.04f:(float)(.55/Math.max(1,Math.max(preview.sizeX(),Math.max(preview.sizeY(),preview.sizeZ()))));
        var facing=state.getValue(ContainerLoaderBlock.FACING);
        var base=CargoTradeTerminalGeometry.facingPoint(new Vec3(21d/16,19.5d/16,28.5d/16),facing);
        HOLOGRAM.render(preview,state,poseStack,buffers,packedLight,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,renderOrigin,base,
            new HolographicProjection.Settings(scale,.05,180,facing));
    }

    @Override
    public AABB getRenderBoundingBox(ContainerLoaderBlockEntity loader) {
        BlockState state = loader.getBlockState();
        Direction facing = state.hasProperty(ContainerLoaderBlock.FACING)
            ? state.getValue(ContainerLoaderBlock.FACING) : Direction.NORTH;
        BlockPos controller = loader.getBlockPos();
        int minX = controller.getX();
        int minY = controller.getY();
        int minZ = controller.getZ();
        int maxX = minX;
        int maxY = minY;
        int maxZ = minZ;
        for (ContainerLoaderBlock.Part part : ContainerLoaderBlock.Part.values()) {
            BlockPos pos = part.position(controller, facing);
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        return new AABB(minX, minY, minZ, maxX + 1.0D, maxY + 1.0D,
            maxZ + 1.0D).inflate(0.125D).minmax(TradeCargoDroneRenderer.bounds(controller,loader.transferFlight(),
                loader.getLevel()==null?0:loader.getLevel().getGameTime(),1));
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
