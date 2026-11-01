package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.PlayerBioPackerBlock;
import cn.or15.cargoverse.blockentity.PlayerBioPackerBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

public final class PlayerBioPackerRenderer implements BlockEntityRenderer<PlayerBioPackerBlockEntity> {
    private static final dev.engine_room.flywheel.lib.model.baked.PartialModel BODY=ModPartialModels.block("player_bio_packer/body");
    private final PlayerTradeAreaMarkerVisual marker=new PlayerTradeAreaMarkerVisual();
    public PlayerBioPackerRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public void render(PlayerBioPackerBlockEntity packer,float partialTick,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        pose.pushPose();
        pose.translate(.5,0,.5);
        float angle=switch(packer.getBlockState().getValue(PlayerBioPackerBlock.FACING)) {
            case EAST -> 270; case SOUTH -> 180; case WEST -> 90; default -> 0;
        };
        pose.mulPose(Axis.YP.rotationDegrees(angle)); pose.translate(-.5,0,-.5);
        CachedBuffers.partial(BODY,packer.getBlockState()).light(light).renderInto(pose,buffers.getBuffer(RenderType.cutout()));
        // Shared marker core centre is y=12.5px; this model places it at y=16.2px.
        pose.translate(1,3.7/16,0);
        marker.render(packer,packer.areaType(),packer.isAreaFormed(),partialTick,pose,buffers,light,overlay);
        pose.popPose();
    }
    @Override public AABB getRenderBoundingBox(PlayerBioPackerBlockEntity packer) { return new AABB(packer.getBlockPos()).inflate(2); }
}
