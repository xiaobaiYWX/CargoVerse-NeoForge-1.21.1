package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.client.gui.terminal.CargoUnloaderDisplay;
import cn.or15.cargoverse.client.gui.terminal.ContainerLoaderDisplay;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiLargeButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.slider.WorldUiSliderComponentRenderer;
import cn.or15.cargoverse.client.worldui.terminal.CargoUnloaderViewState;
import cn.or15.cargoverse.client.worldui.terminal.ContainerLoaderViewState;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderWorldUi;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerCargoTerminalWorldUi;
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

/** Renders the complete player cargo terminal, controls and instruments. */
public final class PlayerCargoTerminalRenderer
    implements BlockEntityRenderer<PlayerCargoTerminalBlockEntity> {
    private static final PartialModel LOADER_MODEL =
        ModPartialModels.block("player_container_loader/complete");
    private static final PartialModel UNLOADER_MODEL =
        ModPartialModels.block("player_cargo_unloader/complete");
    private static final ContainerLoaderDisplay LOADER_DISPLAY =
        new ContainerLoaderDisplay(true);
    private static final CargoUnloaderDisplay UNLOADER_DISPLAY =
        new CargoUnloaderDisplay(true);
    private final Font font;
    private final PlayerTradeAreaMarkerVisual markerVisual = new PlayerTradeAreaMarkerVisual();

    public PlayerCargoTerminalRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override public void render(PlayerCargoTerminalBlockEntity terminal,
                                 float partialTick, PoseStack poseStack,
                                 MultiBufferSource buffers, int packedLight,
                                 int packedOverlay) {
        BlockState state = terminal.getBlockState();
        if (!(state.getBlock() instanceof PlayerCargoTerminalBlock)
            || state.getValue(PlayerCargoTerminalBlock.PART)
                != PlayerCargoTerminalBlock.Part.CONTROLLER) return;
        renderTerminalBody(terminal.terminalType(), state, poseStack, buffers,
            packedLight);
        var mast = PlayerCargoTerminalBlock.Part.MAST.position(terminal.getBlockPos(), state.getValue(PlayerCargoTerminalBlock.FACING));
        poseStack.pushPose();
        poseStack.translate(mast.getX() - terminal.getBlockPos().getX(), 2, mast.getZ() - terminal.getBlockPos().getZ());
        markerVisual.render(terminal, terminal.areaType(), terminal.isAreaFormed(), partialTick,
            poseStack, buffers, packedLight, packedOverlay);
        poseStack.popPose();
        WorldUiTargetSnapshot target = terminal.worldUiTargetSnapshot();
        if (terminal.getLevel() instanceof ClientLevel clientLevel) {
            if (terminal.terminalType() == PlayerCargoTerminalType.LOADER) {
                renderLoaderControls(terminal, clientLevel, state, target,
                    poseStack, buffers, packedLight);
            } else {
                renderUnloaderControls(terminal, clientLevel, state, target,
                    poseStack, buffers, packedLight);
            }
        }
        Vec3 origin = Vec3.atLowerCornerOf(terminal.getBlockPos());
        if (terminal.terminalType() == PlayerCargoTerminalType.LOADER) {
            WorldUiWorldRenderer.render(target, new ContainerLoaderViewState(
                terminal.uiRevision(), terminal.hasTradePointBinding(),
                terminal.loaderDisplay(), terminal.getBlockPos().asLong(), terminal.isAreaUsable()),
                partialTick, poseStack, buffers, font, origin, packedLight,
                packedOverlay);
        } else {
            WorldUiWorldRenderer.render(target, new CargoUnloaderViewState(
                terminal.uiRevision(), terminal.hasTradePointBinding(),
                terminal.unloaderDisplay(), terminal.getBlockPos().asLong(), terminal.isAreaUsable()),
                partialTick, poseStack, buffers, font, origin, packedLight,
                packedOverlay);
        }
    }

    private static void renderTerminalBody(PlayerCargoTerminalType type,
                                           BlockState state,
                                           PoseStack poseStack,
                                           MultiBufferSource buffers,
                                           int packedLight) {
        PartialModel model = type == PlayerCargoTerminalType.LOADER
            ? LOADER_MODEL : UNLOADER_MODEL;
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(
            state.getValue(PlayerCargoTerminalBlock.FACING))));
        // Authored body is lowered by 16px to keep the added mast inside JSON
        // vertex limits. Apply that offset here, not to the baked vertices/UI.
        poseStack.translate(-0.5D, 1.0D, -0.5D);
        CachedBuffers.partial(model, state)
            .light(packedLight)
            .renderInto(poseStack, buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();
    }

    public static void registerWorldUiRenderers() {
        WorldUiRendererRegistry.GLOBAL.register(
            PlayerCargoTerminalWorldUi.LOADER_DEFINITION_ID,
            ContainerLoaderViewState.class,
            PlayerCargoTerminalRenderer::renderLoaderCanvas);
        WorldUiRendererRegistry.GLOBAL.register(
            PlayerCargoTerminalWorldUi.UNLOADER_DEFINITION_ID,
            CargoUnloaderViewState.class,
            PlayerCargoTerminalRenderer::renderUnloaderCanvas);
    }

    private static void renderLoaderCanvas(WorldUiRenderContext context,
                                           ContainerLoaderViewState state) {
        LOADER_DISPLAY.render(context, state);
    }
    private static void renderUnloaderCanvas(WorldUiRenderContext context,
                                             CargoUnloaderViewState state) {
        UNLOADER_DISPLAY.render(context, state);
    }

    private void renderLoaderControls(PlayerCargoTerminalBlockEntity terminal,
                                      ClientLevel level, BlockState state,
                                      WorldUiTargetSnapshot target,
                                      PoseStack poseStack,
                                      MultiBufferSource buffers,
                                      int packedLight) {
        Vec3 origin = Vec3.atLowerCornerOf(terminal.getBlockPos());
        WorldUiSliderComponentRenderer.renderPlaced(
            ContainerLoaderWorldUi.AMOUNT_SLIDER, terminal.requestedUnits(),
            target.requireSurface(ContainerLoaderWorldUi.AMOUNT_SLIDER.sliderId()),
            origin, state, poseStack, buffers, font, packedLight);
        for (var button : ContainerLoaderWorldUi.PHYSICAL_BUTTONS) {
            WorldUiButtonComponentRenderer.renderPlaced(button,
                target.requireSurface(button.buttonId()), origin, level,
                PlayerCargoTerminalWorldUi.LOADER_DEFINITION_ID,
                terminal.getBlockPos(), state, poseStack, buffers, packedLight);
        }
        WorldUiLargeButtonComponentRenderer.renderPlaced(
            ContainerLoaderWorldUi.LOAD_BUTTON,
            target.requireSurface(ContainerLoaderWorldUi.LOAD_BUTTON.buttonId()),
            origin, level, PlayerCargoTerminalWorldUi.LOADER_DEFINITION_ID,
            terminal.getBlockPos(), state, poseStack, buffers, font, packedLight);
    }

    private void renderUnloaderControls(PlayerCargoTerminalBlockEntity terminal,
                                        ClientLevel level, BlockState state,
                                        WorldUiTargetSnapshot target,
                                        PoseStack poseStack,
                                        MultiBufferSource buffers,
                                        int packedLight) {
        Vec3 origin = Vec3.atLowerCornerOf(terminal.getBlockPos());
        WorldUiSliderComponentRenderer.renderPlaced(
            CargoUnloaderWorldUi.AMOUNT_SLIDER, terminal.requestedUnits(),
            target.requireSurface(CargoUnloaderWorldUi.AMOUNT_SLIDER.sliderId()),
            origin, state, poseStack, buffers, font, packedLight);
        for (var button : CargoUnloaderWorldUi.PHYSICAL_BUTTONS) {
            renderSmallButton(terminal, level, state, target, poseStack,
                buffers, packedLight, button, origin);
        }
        WorldUiLargeButtonComponentRenderer.renderPlaced(
            CargoUnloaderWorldUi.UNLOAD_BUTTON,
            target.requireSurface(CargoUnloaderWorldUi.UNLOAD_BUTTON.buttonId()),
            origin, level, PlayerCargoTerminalWorldUi.UNLOADER_DEFINITION_ID,
            terminal.getBlockPos(), state, poseStack, buffers, font, packedLight);
    }

    private static void renderSmallButton(PlayerCargoTerminalBlockEntity terminal,
        ClientLevel level, BlockState state, WorldUiTargetSnapshot target,
        PoseStack poseStack, MultiBufferSource buffers, int packedLight,
        cn.or15.cargoverse.worldui.button.WorldUiButtonInstance button,
        Vec3 origin) {
        WorldUiButtonComponentRenderer.renderPlaced(button,
            target.requireSurface(button.buttonId()), origin, level,
            PlayerCargoTerminalWorldUi.UNLOADER_DEFINITION_ID,
            terminal.getBlockPos(), state, poseStack, buffers, packedLight);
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

    @Override public AABB getRenderBoundingBox(
        PlayerCargoTerminalBlockEntity terminal) {
        BlockState state = terminal.getBlockState();
        Direction facing = state.hasProperty(PlayerCargoTerminalBlock.FACING)
            ? state.getValue(PlayerCargoTerminalBlock.FACING) : Direction.NORTH;
        AABB bounds = new AABB(terminal.getBlockPos());
        if (state.getBlock() instanceof PlayerCargoTerminalBlock block) {
            for (PlayerCargoTerminalBlock.Part part : block.parts()) {
                bounds = bounds.minmax(new AABB(part.position(
                    terminal.getBlockPos(), facing)));
            }
        }
        return bounds.inflate(0.4D);
    }
}
