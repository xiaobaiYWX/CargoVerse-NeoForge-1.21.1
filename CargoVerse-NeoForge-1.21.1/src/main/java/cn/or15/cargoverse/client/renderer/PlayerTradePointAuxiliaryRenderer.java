package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.terminal.PlayerTradeBeaconDisplay;
import cn.or15.cargoverse.client.ponder.PlayerTradePonderPlayback;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiRendererRegistry;
import cn.or15.cargoverse.client.worldui.WorldUiWorldRenderer;
import cn.or15.cargoverse.client.worldui.terminal.PlayerTradeBeaconViewState;
import cn.or15.cargoverse.worldui.terminal.PlayerTradeBeaconWorldUi;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.ponder.api.level.PonderLevel;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Renders the player trade-point beacon. */
public final class PlayerTradePointAuxiliaryRenderer
    implements BlockEntityRenderer<PlayerTradePointAuxiliaryBlockEntity> {
    private static final PartialModel BEACON_BODY =
        ModPartialModels.block("player_trade_beacon/body");
    private static final PartialModel BEACON_ROTOR =
        ModPartialModels.block("player_trade_beacon/rotor");
    private static final double BEACON_ROTOR_PIVOT_X = -8.0D / 16.0D;
    private static final double BEACON_ROTOR_PIVOT_Y = 29.0D / 16.0D;
    private static final double BEACON_ROTOR_PIVOT_Z = 8.0D / 16.0D;
    private static final PlayerTradeBeaconDisplay BEACON_DISPLAY =
        new PlayerTradeBeaconDisplay();
    private final Font font;

    public PlayerTradePointAuxiliaryRenderer(
        BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override public void render(PlayerTradePointAuxiliaryBlockEntity terminal,
        float partialTick, PoseStack poseStack, MultiBufferSource buffers,
        int packedLight, int packedOverlay) {
        BlockState state = terminal.getBlockState();
        if (state.getBlock() instanceof PlayerTradeBeaconBlock
            && state.getValue(PlayerTradeBeaconBlock.PART) == PlayerTradeBeaconBlock.Part.CONTROLLER) {
            renderBeacon(terminal, partialTick, state, poseStack, buffers, packedLight, packedOverlay);
        }
    }

    public static void registerWorldUiRenderer() {
        WorldUiRendererRegistry.GLOBAL.register(
            PlayerTradeBeaconWorldUi.DEFINITION_ID,
            PlayerTradeBeaconViewState.class,
            PlayerTradePointAuxiliaryRenderer::renderBeaconCanvas);
    }

    private static void renderBeaconCanvas(WorldUiRenderContext context,
        PlayerTradeBeaconViewState state) {
        BEACON_DISPLAY.render(context, state);
    }

    @Override public AABB getRenderBoundingBox(
        PlayerTradePointAuxiliaryBlockEntity terminal) {
        BlockState state = terminal.getBlockState();
        AABB bounds = new AABB(terminal.getBlockPos());
        if (!(state.getBlock() instanceof PlayerTradeBeaconBlock)) return bounds;
        Direction facing = state.getValue(PlayerTradeBeaconBlock.FACING);
        for (PlayerTradeBeaconBlock.Part part : PlayerTradeBeaconBlock.Part.values()) {
            bounds = bounds.minmax(new AABB(part.position(terminal.getBlockPos(), facing)));
        }
        return bounds.inflate(0.25D);
    }

    private void renderBeacon(
        PlayerTradePointAuxiliaryBlockEntity beacon, float partialTick,
        BlockState state, PoseStack poseStack, MultiBufferSource buffers,
        int packedLight, int packedOverlay) {
        boolean broadcasting;
        float rotorAngle;
        if (beacon.getLevel() instanceof PonderLevel level) {
            var playback = PlayerTradePonderPlayback.get(level);
            broadcasting = playback != null && beacon.tradePointId() != null;
            rotorAngle = broadcasting ? PlayerTradePointAuxiliaryBlockEntity.beaconRotorAngleAt(
                playback.beaconBroadcastTicks(), partialTick) : 0;
        } else {
            broadcasting = beacon.beaconBroadcasting();
            rotorAngle = beacon.beaconRotorAngle(partialTick);
        }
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
        poseStack.mulPose(Axis.YN.rotationDegrees(rotorAngle));
        poseStack.translate(-BEACON_ROTOR_PIVOT_X,
            -BEACON_ROTOR_PIVOT_Y, -BEACON_ROTOR_PIVOT_Z);
        CachedBuffers.partial(BEACON_ROTOR, state).light(packedLight)
            .renderInto(poseStack, consumer);
        poseStack.popPose();
        poseStack.popPose();

        Vec3 origin = Vec3.atLowerCornerOf(beacon.getBlockPos());
        var target = beacon.worldUiTargetSnapshot();
        WorldUiWorldRenderer.render(target, new PlayerTradeBeaconViewState(
                beacon.uiRevision(), beacon.markerName(),
                broadcasting, beacon.getBlockPos().asLong()),
            partialTick, poseStack, buffers, font, origin, packedLight,
            packedOverlay);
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
