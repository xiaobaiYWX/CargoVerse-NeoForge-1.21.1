package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.blockentity.PlayerTradeAreaMarkerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** Passive rods and terminal masts share the exact same rotor animation. */
public final class PlayerTradeAreaMarkerRenderer implements BlockEntityRenderer<PlayerTradeAreaMarkerBlockEntity> {
    private final PlayerTradeAreaMarkerVisual visual = new PlayerTradeAreaMarkerVisual();
    public PlayerTradeAreaMarkerRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public void render(PlayerTradeAreaMarkerBlockEntity marker, float partialTick, PoseStack poseStack,
        MultiBufferSource buffers, int packedLight, int packedOverlay) {
        visual.render(marker, marker.areaType(), marker.isFormed(), partialTick, poseStack, buffers, packedLight, packedOverlay);
    }
    @Override public AABB getRenderBoundingBox(PlayerTradeAreaMarkerBlockEntity marker) {
        return new AABB(marker.getBlockPos()).inflate(0.4D);
    }
}
