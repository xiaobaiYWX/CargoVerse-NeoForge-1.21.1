package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import cn.or15.cargoverse.block.CargoDockingConnectorTransform;
import cn.or15.cargoverse.blockentity.CargoDockingPortBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.ponder.CargoConnectionPonderPlayback;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

public final class CargoDockingConnectorRenderer implements BlockEntityRenderer<CargoDockingPortBlockEntity> {
    private static final PartialModel RED = ModPartialModels.block("cargo_docking_connector/connector_lock");
    private static final PartialModel BLUE = ModPartialModels.block("cargo_docking_connector/connector_lock_searching");
    private static final PartialModel GREEN = ModPartialModels.block("cargo_docking_connector/connector_lock_connected");

    public CargoDockingConnectorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(CargoDockingPortBlockEntity connector, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (!(connector.getBlockState().getBlock() instanceof CargoDockingConnectorBlock)) return;
        PartialModel model = switch (connector.getBlockState().getValue(CargoDockingConnectorBlock.CONNECTOR_STATE)) {
            case OFF -> RED;
            case SEARCHING -> BLUE;
            case CONNECTED -> GREEN;
        };
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.mulPose(CargoDockingConnectorTransform.rotation(connector.getFacing()));
        var ponder = CargoConnectionPonderPlayback.get(connector.getLevel());
        float angle = ponder == null ? connector.renderedLockAngle(partialTick) : ponder.angle(partialTick);
        poseStack.mulPose(Axis.YP.rotationDegrees(angle));
        poseStack.translate(-0.5D, -0.5D, -0.5D);
        CachedBuffers.partial(model, connector.getBlockState())
            .light(packedLight).renderInto(poseStack, buffers.getBuffer(RenderType.solid()));
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(CargoDockingPortBlockEntity connector) {
        return new AABB(connector.getBlockPos()).inflate(0.5D);
    }
}
