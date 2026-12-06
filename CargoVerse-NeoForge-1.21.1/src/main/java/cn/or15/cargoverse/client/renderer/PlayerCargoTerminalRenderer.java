package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.client.ponder.PlayerTradePonderPlayback;
import cn.or15.cargoverse.client.gui.terminal.CargoAcquisitionDisplay;
import cn.or15.cargoverse.client.gui.terminal.CargoSalesDisplay;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiLargeButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiToggleComponentRenderer;
import cn.or15.cargoverse.client.worldui.slider.WorldUiSliderComponentRenderer;
import cn.or15.cargoverse.client.worldui.terminal.CargoAcquisitionViewState;
import cn.or15.cargoverse.client.worldui.terminal.ContainerLoaderViewState;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.terminal.PlayerCargoTerminalWorldUi;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.ponder.api.level.PonderLevel;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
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
    private static final CargoSalesDisplay LOADER_DISPLAY =
        new CargoSalesDisplay();
    private static final cn.or15.cargoverse.client.gui.instrument.HolographicProjection HOLOGRAM =
        new cn.or15.cargoverse.client.gui.instrument.HolographicProjection(
            cn.or15.cargoverse.client.gui.instrument.InstrumentInfo.localized("container_preview"));
    private static final CargoAcquisitionDisplay UNLOADER_DISPLAY =
        new CargoAcquisitionDisplay();
    private final Font font;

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
        var level = terminal.getLevel();
        var playback = PlayerTradePonderPlayback.get(level);
        boolean loading = terminal.terminalType() == PlayerCargoTerminalType.LOADER;
        if (level != null) {
            var flight = playback == null ? terminal.transferFlight() : playback.flight(terminal.getBlockPos());
            double time = playback == null
                ? DroneRenderTime.atFrame(level.getGameTime(), partialTick) : playback.time(partialTick);
            TradeCargoDroneRenderer.render(terminal.getBlockPos(), state.getValue(PlayerCargoTerminalBlock.FACING),
                !loading, true, "", flight, time, state, poseStack, buffers, packedLight);
        }
        WorldUiTargetSnapshot target = terminal.worldUiTargetSnapshot();
        Vec3 origin = Vec3.atLowerCornerOf(terminal.getBlockPos());
        if (level instanceof ClientLevel clientLevel) {
            var toggle = PlayerCargoTerminalWorldUi.AREA_VISIBILITY_TOGGLE;
            WorldUiToggleComponentRenderer.renderPlaced(toggle, terminal.areaVisible(),
                target.requireSurface(toggle.buttonId()), Vec3.atLowerCornerOf(terminal.getBlockPos()),
                clientLevel, target.definitionId(), terminal.getBlockPos(), state, poseStack, buffers, packedLight);
            if (loading) {
                renderLoaderControls(terminal, clientLevel, state, target,
                    poseStack, buffers, packedLight);
            } else {
                renderUnloaderControls(terminal, clientLevel, state, target,
                    poseStack, buffers, packedLight);
            }
        } else if (playback != null) {
            var physical = loading ? PlayerCargoTerminalWorldUi.LOADER_PHYSICAL_BUTTONS : PlayerCargoTerminalWorldUi.UNLOADER_PHYSICAL_BUTTONS;
            var large = loading ? PlayerCargoTerminalWorldUi.LOADER_LARGE_BUTTONS : PlayerCargoTerminalWorldUi.UNLOADER_LARGE_BUTTONS;
            for (var button : physical) {
                float progress = playback.progress(terminal.getBlockPos(), button.buttonId(), button.component().animation(), partialTick);
                WorldUiButtonComponentRenderer.renderPlaced(button, target.requireSurface(button.buttonId()), origin,
                    progress, state, poseStack, buffers, packedLight);
            }
            for (var button : large) {
                float progress = playback.progress(terminal.getBlockPos(), button.buttonId(), button.component().animation(), partialTick);
                WorldUiLargeButtonComponentRenderer.renderPlaced(button, target.requireSurface(button.buttonId()), origin,
                    progress, state, poseStack, buffers, font, packedLight);
            }
        }
        renderPreview(terminal,state,poseStack,buffers,packedLight);
        if (loading) {
            boolean areaUsable = level instanceof PonderLevel || terminal.isAreaUsable();
            WorldUiWorldRenderer.render(target, new ContainerLoaderViewState(
                terminal.uiRevision(), terminal.hasTradePointBinding(),
                terminal.loaderDisplay(), terminal.getBlockPos().asLong(), areaUsable),
                partialTick, poseStack, buffers, font, origin, packedLight,
                packedOverlay);
        } else {
            WorldUiWorldRenderer.render(target, new CargoAcquisitionViewState(
                terminal.uiRevision(), terminal.hasTradePointBinding(),
                terminal.unloaderDisplay(), terminal.unloadingMass(), terminal.getBlockPos().asLong()),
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
        poseStack.translate(-0.5D,0,-0.5D);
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
            CargoAcquisitionViewState.class,
            PlayerCargoTerminalRenderer::renderUnloaderCanvas);
    }

    private static void renderLoaderCanvas(WorldUiRenderContext context,
                                           ContainerLoaderViewState state) {
        LOADER_DISPLAY.render(context, state);
    }
    private static void renderUnloaderCanvas(WorldUiRenderContext context,
                                             CargoAcquisitionViewState state) {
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
            PlayerCargoTerminalWorldUi.AMOUNT_SLIDER, terminal.requestedUnits(),
            target.requireSurface(PlayerCargoTerminalWorldUi.AMOUNT_SLIDER.sliderId()),
            origin, state, poseStack, buffers, font, packedLight);
        for (var button : PlayerCargoTerminalWorldUi.LOADER_PHYSICAL_BUTTONS) {
            WorldUiButtonComponentRenderer.renderPlaced(button,
                target.requireSurface(button.buttonId()), origin, level,
                PlayerCargoTerminalWorldUi.LOADER_DEFINITION_ID,
                terminal.getBlockPos(), state, poseStack, buffers, packedLight);
        }
        for (var button : PlayerCargoTerminalWorldUi.LOADER_LARGE_BUTTONS) {
            WorldUiLargeButtonComponentRenderer.renderPlaced(button, target.requireSurface(button.buttonId()),
                origin, level, PlayerCargoTerminalWorldUi.LOADER_DEFINITION_ID,
                terminal.getBlockPos(), state, poseStack, buffers, font, packedLight);
        }
    }

    private static void renderPreview(PlayerCargoTerminalBlockEntity terminal,BlockState state,
                                      PoseStack poseStack,MultiBufferSource buffers,int packedLight) {
        Vec3 origin = Vec3.atLowerCornerOf(terminal.getBlockPos());
        var preview = terminal.preview();
        var facing = state.getValue(PlayerCargoTerminalBlock.FACING);
        float scale = preview.isEmpty() ? .04f : (float) (.55 / Math.max(1, Math.max(preview.sizeX(), Math.max(preview.sizeY(), preview.sizeZ()))));
        var base = cn.or15.cargoverse.worldui.terminal.CargoTradeTerminalGeometry.facingPoint(new Vec3((terminal.terminalType()==PlayerCargoTerminalType.LOADER?-5d:21d)/16,19.5d/16,28.5d/16),facing);
        HOLOGRAM.render(preview,state,poseStack,buffers,packedLight,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,origin,base,
            new cn.or15.cargoverse.client.gui.instrument.HolographicProjection.Settings(scale,.05,180,facing));
    }

    private void renderUnloaderControls(PlayerCargoTerminalBlockEntity terminal,
                                        ClientLevel level, BlockState state,
                                        WorldUiTargetSnapshot target,
                                        PoseStack poseStack,
                                        MultiBufferSource buffers,
                                        int packedLight) {
        Vec3 origin = Vec3.atLowerCornerOf(terminal.getBlockPos());
        WorldUiSliderComponentRenderer.renderPlaced(
            PlayerCargoTerminalWorldUi.UNLOAD_AMOUNT_SLIDER, terminal.requestedUnits(),
            target.requireSurface(PlayerCargoTerminalWorldUi.UNLOAD_AMOUNT_SLIDER.sliderId()),
            origin, state, poseStack, buffers, font, packedLight);
        for (var button : PlayerCargoTerminalWorldUi.UNLOADER_PHYSICAL_BUTTONS) {
            renderSmallButton(terminal, level, state, target, poseStack,
                buffers, packedLight, button, origin);
        }
        for (var button : PlayerCargoTerminalWorldUi.UNLOADER_LARGE_BUTTONS) {
            WorldUiLargeButtonComponentRenderer.renderPlaced(button, target.requireSurface(button.buttonId()),
                origin, level, PlayerCargoTerminalWorldUi.UNLOADER_DEFINITION_ID,
                terminal.getBlockPos(), state, poseStack, buffers, font, packedLight);
        }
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
        bounds = bounds.minmax(TradeCargoDroneRenderer.bounds(terminal.getBlockPos(), terminal.transferFlight(),
                terminal.getLevel() == null ? 0 : terminal.getLevel().getGameTime(),2));
        return bounds.inflate(0.4D);
    }
}
