package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.blockentity.TradeMapTableBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.MapItem;

/** Uses vanilla's cached 128x128 map texture and item-frame decoration rules. */
public final class TradeMapTableRenderer implements BlockEntityRenderer<TradeMapTableBlockEntity> {
    public TradeMapTableRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public void render(TradeMapTableBlockEntity table, float partialTick, PoseStack poses,
            MultiBufferSource buffers, int light, int overlay) {
        if (table.getLevel() == null || table.map().isEmpty()) return;
        var id = table.map().get(DataComponents.MAP_ID);
        var data = MapItem.getSavedData(table.map(), table.getLevel());
        if (id == null || data == null) return;
        poses.pushPose();
        try {
            // Pixel X points east, pixel Y points south; north stays north at rotation 0.
            poses.translate(0.5D, 13.0D / 16 + 1.0D / 512, 0.5D);
            poses.mulPose(Axis.XP.rotationDegrees(90));
            poses.mulPose(Axis.ZP.rotationDegrees(table.rotation() * 90));
            poses.scale(1.0F / 128, 1.0F / 128, 1.0F / 128);
            poses.translate(-64, -64, 0);
            Minecraft.getInstance().gameRenderer.getMapRenderer().render(poses, buffers, id, data, true, light);
        } finally { poses.popPose(); }
    }

    @Override public int getViewDistance() { return TradeMapTableBlockEntity.VIEW_DISTANCE; }
}
