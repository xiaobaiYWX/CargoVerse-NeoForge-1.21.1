package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.PlayerWarehouseTerminalBlock;
import cn.or15.cargoverse.client.gui.terminal.PlayerWarehouseTerminalDisplay;
import cn.or15.cargoverse.client.worldui.terminal.PlayerWarehouseManagementViewState;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi;
import cn.or15.cargoverse.client.worldui.slider.WorldUiSliderComponentRenderer;
import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.block.PlayerWarehouseInformationCabinetBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.terminal.PlayerTradeBeaconDisplay;
import cn.or15.cargoverse.client.gui.terminal.PlayerWarehouseInformationCabinetDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiLargeButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.button.WorldUiToggleComponentRenderer;
import cn.or15.cargoverse.client.worldui.terminal.PlayerTradeBeaconViewState;
import cn.or15.cargoverse.client.worldui.terminal.PlayerWarehouseInformationCabinetViewState;
import cn.or15.cargoverse.worldui.terminal.PlayerTradeBeaconWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseInformationCabinetWorldUi;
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

/** Renders player trade-point inventory and beacon auxiliary terminals. */
public final class PlayerTradePointAuxiliaryRenderer
    implements BlockEntityRenderer<PlayerTradePointAuxiliaryBlockEntity> {
    private static final PartialModel BEACON_BODY =
        ModPartialModels.block("player_trade_beacon/body");
    private static final PartialModel BEACON_ROTOR =
        ModPartialModels.block("player_trade_beacon/rotor");
    private static final PartialModel INFORMATION_CABINET_BODY =
        ModPartialModels.block("player_warehouse_information_cabinet/body");
    private static final double BEACON_ROTOR_PIVOT_X = -8.0D / 16.0D;
    private static final double BEACON_ROTOR_PIVOT_Y = 29.0D / 16.0D;
    private static final double BEACON_ROTOR_PIVOT_Z = 8.0D / 16.0D;
    private static final PlayerTradeBeaconDisplay BEACON_DISPLAY =
        new PlayerTradeBeaconDisplay();
    private static final PlayerWarehouseInformationCabinetDisplay
        INFORMATION_CABINET_DISPLAY =
            new PlayerWarehouseInformationCabinetDisplay();
    private static final PartialModel BODY = ModPartialModels.block("player_trade_inventory_terminal/body");
    private static final PlayerWarehouseTerminalDisplay DISPLAY = new PlayerWarehouseTerminalDisplay();
    private final Font font;
    private final PlayerTradeAreaMarkerVisual markerVisual = new PlayerTradeAreaMarkerVisual();

    public PlayerTradePointAuxiliaryRenderer(
        BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override public void render(PlayerTradePointAuxiliaryBlockEntity terminal,
        float partialTick, PoseStack poseStack, MultiBufferSource buffers,
        int packedLight, int packedOverlay) {
        BlockState state = terminal.getBlockState();
        if (state.getBlock() instanceof PlayerTradeBeaconBlock) {
            if (state.getValue(PlayerTradeBeaconBlock.PART)
                == PlayerTradeBeaconBlock.Part.CONTROLLER) {
                renderBeacon(terminal, partialTick, state, poseStack, buffers,
                    packedLight, packedOverlay);
            }
            return;
        }
        if (state.getBlock()
            instanceof PlayerWarehouseInformationCabinetBlock) {
            if (state.getValue(PlayerWarehouseInformationCabinetBlock.PART)
                == PlayerWarehouseInformationCabinetBlock.Part.CONTROLLER) {
                renderInformationCabinet(terminal, partialTick, state,
                    poseStack, buffers, packedLight, packedOverlay);
            }
            return;
        }
        if (!(state.getBlock() instanceof PlayerWarehouseTerminalBlock)
            || state.getValue(PlayerWarehouseTerminalBlock.PART)
                != PlayerWarehouseTerminalBlock.Part.CONTROLLER) return;
        Vec3 origin = Vec3.atLowerCornerOf(terminal.getBlockPos());
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(
            state.getValue(PlayerWarehouseTerminalBlock.FACING))));
        // Source body is lowered 16px to keep the new mast inside vanilla JSON bounds.
        poseStack.translate(-0.5D, 1.0D, -0.5D);
        CachedBuffers.partial(BODY, state).light(packedLight).renderInto(
            poseStack, buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();

        var mast = PlayerWarehouseTerminalBlock.Part.MAST.position(terminal.getBlockPos(), state.getValue(PlayerWarehouseTerminalBlock.FACING));
        poseStack.pushPose();
        poseStack.translate(mast.getX() - terminal.getBlockPos().getX(), 2, mast.getZ() - terminal.getBlockPos().getZ());
        markerVisual.render(terminal, terminal.areaType(), terminal.isAreaFormed(), partialTick,
            poseStack, buffers, packedLight, packedOverlay);
        poseStack.popPose();

        var target = terminal.worldUiTargetSnapshot();
        if (terminal.getLevel() instanceof ClientLevel level) {
            for (var button : PlayerWarehouseTerminalWorldUi.NORMAL_BUTTONS) {
                WorldUiButtonComponentRenderer.renderPlaced(button,
                    target.requireSurface(button.buttonId()), origin, level,
                    PlayerWarehouseTerminalWorldUi.DEFINITION_ID,
                    terminal.getBlockPos(), state, poseStack, buffers, packedLight);
            }
            for (var button : PlayerWarehouseTerminalWorldUi.LARGE_BUTTONS) {
                WorldUiLargeButtonComponentRenderer.renderPlaced(button,
                    target.requireSurface(button.buttonId()), origin, level,
                    PlayerWarehouseTerminalWorldUi.DEFINITION_ID,
                    terminal.getBlockPos(), state, poseStack, buffers, font,
                    packedLight);
            }
            for (var toggle : PlayerWarehouseTerminalWorldUi.TOGGLE_BUTTONS) {
                WorldUiToggleComponentRenderer.renderPlaced(toggle,
                    terminal.warehouseUnloading(), target.requireSurface(
                        toggle.buttonId()), origin, level,
                    PlayerWarehouseTerminalWorldUi.DEFINITION_ID,
                    terminal.getBlockPos(), state, poseStack, buffers,
                    packedLight);
            }
            WorldUiSliderComponentRenderer.renderPlaced(
                PlayerWarehouseTerminalWorldUi.AMOUNT_SLIDER,
                terminal.warehouseRequestedUnits(), target.requireSurface(
                    PlayerWarehouseTerminalWorldUi.AMOUNT_SLIDER.sliderId()),
                origin, state, poseStack, buffers, font, packedLight);
        }
        WorldUiWorldRenderer.render(target,
            new PlayerWarehouseManagementViewState(terminal.uiRevision(),
                terminal.tradePointId() != null,
                terminal.warehouseType(),
                terminal.warehouseTransfer(),
                terminal.getBlockPos().asLong()),
            partialTick, poseStack, buffers, font, origin, packedLight,
            packedOverlay);
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(PlayerWarehouseTerminalWorldUi.DEFINITION_ID,
            PlayerWarehouseManagementViewState.class, (context, view) -> DISPLAY.render(context, view));
        WorldUiRendererRegistry.GLOBAL.register(
            PlayerTradeBeaconWorldUi.DEFINITION_ID,
            PlayerTradeBeaconViewState.class,
            PlayerTradePointAuxiliaryRenderer::renderBeaconCanvas);
        WorldUiRendererRegistry.GLOBAL.register(
            PlayerWarehouseInformationCabinetWorldUi.DEFINITION_ID,
            PlayerWarehouseInformationCabinetViewState.class,
            PlayerTradePointAuxiliaryRenderer::renderInformationCabinetCanvas);
    }

    private static void renderBeaconCanvas(WorldUiRenderContext context,
        PlayerTradeBeaconViewState state) {
        BEACON_DISPLAY.render(context, state);
    }

    private static void renderInformationCabinetCanvas(
        WorldUiRenderContext context, PlayerWarehouseInformationCabinetViewState state) {
        INFORMATION_CABINET_DISPLAY.render(context, state);
    }


    @Override public AABB getRenderBoundingBox(
        PlayerTradePointAuxiliaryBlockEntity terminal) {
        BlockState state = terminal.getBlockState();
        if (state.getBlock() instanceof PlayerTradeBeaconBlock) {
            Direction facing = state.getValue(PlayerTradeBeaconBlock.FACING);
            AABB bounds = new AABB(terminal.getBlockPos());
            for (PlayerTradeBeaconBlock.Part part
                : PlayerTradeBeaconBlock.Part.values()) {
                bounds = bounds.minmax(new AABB(part.position(
                    terminal.getBlockPos(), facing)));
            }
            return bounds.inflate(0.25D);
        }
        if (state.getBlock()
            instanceof PlayerWarehouseInformationCabinetBlock) {
            Direction facing = state.getValue(
                PlayerWarehouseInformationCabinetBlock.FACING);
            AABB bounds = new AABB(terminal.getBlockPos());
            for (PlayerWarehouseInformationCabinetBlock.Part part
                : PlayerWarehouseInformationCabinetBlock.Part.values()) {
                bounds = bounds.minmax(new AABB(part.position(
                    terminal.getBlockPos(), facing)));
            }
            return bounds.inflate(0.125D);
        }
        if (state.getBlock() instanceof PlayerWarehouseTerminalBlock) {
            var bounds = new AABB(terminal.getBlockPos());
            for (var part : PlayerWarehouseTerminalBlock.Part.values())
                bounds = bounds.minmax(new AABB(part.position(terminal.getBlockPos(), state.getValue(PlayerWarehouseTerminalBlock.FACING))));
            return bounds.inflate(0.125D);
        }
        return new AABB(terminal.getBlockPos());
    }

    private void renderBeacon(
        PlayerTradePointAuxiliaryBlockEntity beacon, float partialTick,
        BlockState state, PoseStack poseStack, MultiBufferSource buffers,
        int packedLight, int packedOverlay) {
        var consumer = buffers.getBuffer(RenderType.cutout());
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(
            state.getValue(PlayerTradeBeaconBlock.FACING))));
        poseStack.translate(-0.5D, 1.0D, -0.5D);
        CachedBuffers.partial(BEACON_BODY, state).light(packedLight)
            .renderInto(poseStack, consumer);

        poseStack.pushPose();
        poseStack.translate(BEACON_ROTOR_PIVOT_X,
            BEACON_ROTOR_PIVOT_Y, BEACON_ROTOR_PIVOT_Z);
        poseStack.mulPose(Axis.YN.rotationDegrees(
            beacon.beaconRotorAngle(partialTick)));
        poseStack.translate(-BEACON_ROTOR_PIVOT_X,
            -BEACON_ROTOR_PIVOT_Y, -BEACON_ROTOR_PIVOT_Z);
        CachedBuffers.partial(BEACON_ROTOR, state).light(packedLight)
            .renderInto(poseStack, consumer);
        poseStack.popPose();
        poseStack.popPose();

        Vec3 origin = Vec3.atLowerCornerOf(beacon.getBlockPos());
        var target = beacon.worldUiTargetSnapshot();
        if (beacon.getLevel() instanceof ClientLevel level) {
            for (var toggle : PlayerTradeBeaconWorldUi.TOGGLE_BUTTONS) {
                WorldUiToggleComponentRenderer.renderPlaced(toggle,
                    beacon.beaconBroadcasting(), target.requireSurface(
                        toggle.buttonId()), origin, level,
                    PlayerTradeBeaconWorldUi.DEFINITION_ID,
                    beacon.getBlockPos(), state, poseStack, buffers,
                    packedLight);
            }
            for (var button : PlayerTradeBeaconWorldUi.LARGE_BUTTONS) {
                WorldUiLargeButtonComponentRenderer.renderPlaced(button,
                    target.requireSurface(button.buttonId()), origin, level,
                    PlayerTradeBeaconWorldUi.DEFINITION_ID,
                    beacon.getBlockPos(), state, poseStack, buffers, font,
                    packedLight);
            }
        }
        WorldUiWorldRenderer.render(target, new PlayerTradeBeaconViewState(
                beacon.uiRevision(), beacon.markerName(),
                beacon.beaconBroadcasting(), beacon.getBlockPos().asLong()),
            partialTick, poseStack, buffers, font, origin, packedLight,
            packedOverlay);
    }

    private void renderInformationCabinet(
        PlayerTradePointAuxiliaryBlockEntity cabinet, float partialTick,
        BlockState state, PoseStack poseStack, MultiBufferSource buffers,
        int packedLight, int packedOverlay) {
        Vec3 origin = Vec3.atLowerCornerOf(cabinet.getBlockPos());
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotationDegrees(
            state.getValue(PlayerWarehouseInformationCabinetBlock.FACING))));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        CachedBuffers.partial(INFORMATION_CABINET_BODY, state)
            .light(packedLight).renderInto(poseStack,
                buffers.getBuffer(RenderType.cutout()));
        poseStack.popPose();

        var target = cabinet.worldUiTargetSnapshot();
        if (cabinet.getLevel() instanceof ClientLevel level) {
            for (var button
                : PlayerWarehouseInformationCabinetWorldUi.NORMAL_BUTTONS) {
                WorldUiButtonComponentRenderer.renderPlaced(button,
                    target.requireSurface(button.buttonId()), origin, level,
                    PlayerWarehouseInformationCabinetWorldUi.DEFINITION_ID,
                    cabinet.getBlockPos(), state, poseStack, buffers,
                    packedLight);
            }
            for (var button
                : PlayerWarehouseInformationCabinetWorldUi.LARGE_BUTTONS) {
                WorldUiLargeButtonComponentRenderer.renderPlaced(button,
                    target.requireSurface(button.buttonId()), origin, level,
                    PlayerWarehouseInformationCabinetWorldUi.DEFINITION_ID,
                    cabinet.getBlockPos(), state, poseStack, buffers, font,
                    packedLight);
            }
        }
        WorldUiWorldRenderer.render(target,
            new PlayerWarehouseInformationCabinetViewState(cabinet.uiRevision(),
                cabinet.tradePointId() != null, cabinet.warehouseRows(),
                cabinet.page(), cabinet.saleMode(),
                cabinet.getBlockPos().asLong()), partialTick, poseStack,
            buffers, font, origin, packedLight, packedOverlay);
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
