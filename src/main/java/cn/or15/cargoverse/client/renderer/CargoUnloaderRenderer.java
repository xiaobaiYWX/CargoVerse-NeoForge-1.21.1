package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.client.worldui.button.WorldUiLargeButtonComponentRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import cn.or15.cargoverse.block.CargoUnloaderBlock;
import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.terminal.NaturalCargoAcquisitionDisplay;
import cn.or15.cargoverse.client.gui.instrument.HolographicProjection;
import cn.or15.cargoverse.client.gui.instrument.InstrumentInfo;
import cn.or15.cargoverse.worldui.terminal.NaturalCargoTerminalGeometry;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.slider.WorldUiSliderComponentRenderer;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.terminal.NaturalCargoAcquisitionViewState;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderWorldUi;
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

/** Draws the complete cargo acquisition model from the lower-front controller. */
public final class CargoUnloaderRenderer
    implements BlockEntityRenderer<CargoUnloaderBlockEntity> {
    private static final PartialModel MODEL =
        ModPartialModels.block("cargo_unloader/complete");
    private static final NaturalCargoAcquisitionDisplay DISPLAY = new NaturalCargoAcquisitionDisplay();
    private static final HolographicProjection HOLOGRAM = new HolographicProjection(InstrumentInfo.localized("container_preview"));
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
        CachedBuffers.partial(MODEL, state)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();

        if (unloader.getLevel() instanceof ClientLevel clientLevel) {
            renderControls(unloader, clientLevel, state, target, poseStack,
                buffers, packedLight);
        }

        if(unloader.getLevel()!=null)TradeCargoDroneRenderer.render(unloader.getBlockPos(),state.getValue(CargoUnloaderBlock.FACING),true,
            unloader.transferFlight(),unloader.getLevel().getGameTime()+partialTick,state,poseStack,buffers,packedLight);

        WorldUiWorldRenderer.render(target,
            new NaturalCargoAcquisitionViewState(unloader.uiRevision(),
                unloader.hasTradePointBinding(), unloader.display(),unloader.requestedMass(),
                unloader.getBlockPos().asLong()),
            partialTick, poseStack, buffers, this.font,
            Vec3.atLowerCornerOf(unloader.getBlockPos()), packedLight, packedOverlay);
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(
            CargoUnloaderWorldUi.DEFINITION_ID,
            NaturalCargoAcquisitionViewState.class,
            CargoUnloaderRenderer::renderCanvas);
    }

    private static void renderCanvas(WorldUiRenderContext context,
                                     NaturalCargoAcquisitionViewState state) {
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
        for (var button : CargoUnloaderWorldUi.PHYSICAL_BUTTONS) {
            WorldUiButtonComponentRenderer.renderPlaced(button,
                target.requireSurface(button.buttonId()), renderOrigin, level,
                CargoUnloaderWorldUi.DEFINITION_ID, unloader.getBlockPos(),
                state, poseStack, buffers, packedLight);
        }
        WorldUiLargeButtonComponentRenderer.renderPlaced(
            CargoUnloaderWorldUi.PREVIEW_BUTTON,target.requireSurface("preview"),renderOrigin,level,
            CargoUnloaderWorldUi.DEFINITION_ID,unloader.getBlockPos(),state,poseStack,buffers,this.font,packedLight);
        var preview=unloader.preview();
        float scale=preview.isEmpty()?.04f:(float)(.55/Math.max(1,Math.max(preview.sizeX(),Math.max(preview.sizeY(),preview.sizeZ()))));
        var facing=state.getValue(CargoUnloaderBlock.FACING);
        var base=NaturalCargoTerminalGeometry.facingPoint(new Vec3(21d/16,19.5d/16,28.5d/16),facing);
        HOLOGRAM.render(preview,state,poseStack,buffers,packedLight,OverlayTexture.NO_OVERLAY,renderOrigin,base,
            new HolographicProjection.Settings(scale,.05,90,facing));
    }

    @Override
    public AABB getRenderBoundingBox(CargoUnloaderBlockEntity unloader) {
        BlockState state = unloader.getBlockState();
        Direction facing = state.hasProperty(CargoUnloaderBlock.FACING)
            ? state.getValue(CargoUnloaderBlock.FACING) : Direction.NORTH;
        BlockPos controller = unloader.getBlockPos();
        int minX = controller.getX();
        int minY = controller.getY();
        int minZ = controller.getZ();
        int maxX = minX;
        int maxY = minY;
        int maxZ = minZ;
        for (CargoUnloaderBlock.Part part : CargoUnloaderBlock.Part.values()) {
            BlockPos pos = part.position(controller, facing);
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        return new AABB(minX, minY, minZ, maxX + 1.0D, maxY + 1.0D,
            maxZ + 1.0D).inflate(0.125D).minmax(TradeCargoDroneRenderer.bounds(controller,unloader.transferFlight(),
                unloader.getLevel()==null?0:unloader.getLevel().getGameTime()));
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
