package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.ContainerLoaderBlock;
import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.terminal.ContainerLoaderDisplay;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiLargeButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.slider.WorldUiSliderComponentRenderer;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.terminal.ContainerLoaderViewState;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderWorldUi;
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
    private static final ContainerLoaderDisplay DISPLAY =
        new ContainerLoaderDisplay();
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
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(
            state.getValue(ContainerLoaderBlock.FACING))));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        CachedBuffers.partial(MODEL, state)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        if (loader.getLevel() instanceof ClientLevel clientLevel) {
        renderPhysicalControls(loader, clientLevel, state, poseStack,
                buffers, packedLight);
        }
        poseStack.popPose();

        WorldUiWorldRenderer.render(loader.worldUiTargetSnapshot(),
            new ContainerLoaderViewState(loader.uiRevision(), loader.display(),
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

    private void renderPhysicalControls(ContainerLoaderBlockEntity loader,
                                        ClientLevel clientLevel,
                                        BlockState state,
                                        PoseStack poseStack,
                                        MultiBufferSource buffers,
                                        int packedLight) {
        renderTopButton(loader, clientLevel, state, poseStack, buffers,
            packedLight, ContainerLoaderWorldUi.PREVIOUS_CONTAINER_BUTTON,
            29.0D, 28.5D);
        renderTopButton(loader, clientLevel, state, poseStack, buffers,
            packedLight, ContainerLoaderWorldUi.NEXT_CONTAINER_BUTTON,
            29.0D, 24.5D);
        poseStack.pushPose();
        rotateConsole(poseStack);
        renderButton(loader, clientLevel, state, poseStack, buffers,
            packedLight, ContainerLoaderWorldUi.PREVIOUS_CARGO_BUTTON,
            27.0D, 3.0D);
        renderButton(loader, clientLevel, state, poseStack, buffers,
            packedLight, ContainerLoaderWorldUi.NEXT_CARGO_BUTTON,
            23.0D, 3.0D);
        poseStack.pushPose();
        poseStack.translate(-4.0D / 16.0D, 12.751D / 16.0D,
            1.75D / 16.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.translate(-8.0D / 16.0D, 0.0D, -1.25D / 16.0D);
        WorldUiSliderComponentRenderer.render(
            ContainerLoaderWorldUi.AMOUNT_SLIDER, loader.requestedUnits(),
            state, poseStack, buffers, this.font, packedLight);
        poseStack.popPose();
        poseStack.pushPose();
        poseStack.translate(10.0D / 16.0D, 12.751D / 16.0D,
            2.5D / 16.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.translate(-8.0D / 16.0D, 0.0D, -8.5D / 16.0D);
        WorldUiLargeButtonComponentRenderer.render(
            ContainerLoaderWorldUi.LOAD_BUTTON, clientLevel,
            ContainerLoaderWorldUi.DEFINITION_ID, loader.getBlockPos(), state,
            poseStack, buffers, this.font, packedLight);
        poseStack.popPose();
        poseStack.popPose();
    }

    private static void renderTopButton(ContainerLoaderBlockEntity loader,
                                        ClientLevel clientLevel,
                                        BlockState state,
                                        PoseStack poseStack,
                                        MultiBufferSource buffers,
                                        int packedLight,
                                        cn.or15.cargoverse.worldui.button.WorldUiButtonInstance button,
                                        double centerXMcpx,
                                        double centerYMcpx) {
        poseStack.pushPose();
        poseStack.translate(centerXMcpx / 16.0D, centerYMcpx / 16.0D,
            ContainerLoaderWorldUi.TOP_BUTTON_BASE_Z_MCPX / 16.0D);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.translate(-8.0D / 16.0D, 0.0D, -8.0D / 16.0D);
        WorldUiButtonComponentRenderer.render(button, clientLevel,
            ContainerLoaderWorldUi.DEFINITION_ID, loader.getBlockPos(), state,
            poseStack, buffers, packedLight);
        poseStack.popPose();
    }

    private static void renderButton(ContainerLoaderBlockEntity loader,
                                     ClientLevel clientLevel,
                                     BlockState state,
                                     PoseStack poseStack,
                                     MultiBufferSource buffers,
                                     int packedLight,
                                     cn.or15.cargoverse.worldui.button.WorldUiButtonInstance button,
                                     double centerXMcpx,
                                     double centerZMcpx) {
        poseStack.pushPose();
        poseStack.translate((centerXMcpx - 8.0D) / 16.0D,
            12.751D / 16.0D, (centerZMcpx - 8.0D) / 16.0D);
        WorldUiButtonComponentRenderer.render(button, clientLevel,
            ContainerLoaderWorldUi.DEFINITION_ID, loader.getBlockPos(), state,
            poseStack, buffers, packedLight);
        poseStack.popPose();
    }

    private static void rotateConsole(PoseStack poseStack) {
        poseStack.translate(23.0D / 16.0D, 12.0D / 16.0D, 4.0D / 16.0D);
        poseStack.mulPose(Axis.XP.rotationDegrees(-22.5F));
        poseStack.translate(-23.0D / 16.0D, -12.0D / 16.0D,
            -4.0D / 16.0D);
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
