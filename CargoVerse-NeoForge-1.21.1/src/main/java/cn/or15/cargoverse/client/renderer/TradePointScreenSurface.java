package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.TradePointDisplayPanelBlock;
import cn.or15.cargoverse.blockentity.TradePointDisplayPanelBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

/** Pixel coordinates on the front face of a vertically assembled trade-point screen. */
final class TradePointScreenSurface {
    private TradePointScreenSurface() {}

    static boolean begin(TradePointDisplayPanelBlockEntity panel, PoseStack pose, int width) {
        var state = panel.getBlockState();
        var size = panel.size();
        if (size == null || panel.getLevel() == null || !state.getValue(TradePointDisplayPanelBlock.CONTROLLER)) return false;
        var facing = state.getValue(TradePointDisplayPanelBlock.FACING);
        if (!size.isLoaded(panel.getLevel(), panel.getBlockPos(), facing)) return false;

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
        pose.translate(0.5, size.height(), 3.0 / 16 - 0.5 - 0.004);
        float scale = (float) size.width() / width;
        pose.scale(-scale, -scale, scale);
        return true;
    }

    static AABB bounds(TradePointDisplayPanelBlockEntity panel) {
        var pos = panel.getBlockPos();
        return panel.size() == null ? new AABB(pos)
            : new AABB(pos).minmax(new AABB(panel.size().upperRight(pos,
                panel.getBlockState().getValue(TradePointDisplayPanelBlock.FACING))));
    }

    static void centeredText(Font font, Component text, float x, float y, float z, int maxWidth,
                             float scale, int color, PoseStack pose, MultiBufferSource buffers) {
        String value = text.getString();
        int limit = (int) (maxWidth / scale);
        if (font.width(value) > limit) {
            value = font.plainSubstrByWidth(value, limit - font.width("...")) + "...";
        }
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(scale, scale, scale);
        font.drawInBatch(value, -font.width(value) / 2.0F, -font.lineHeight / 2.0F, color, false,
            pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    static void quad(VertexConsumer vertices, PoseStack pose, int x, int y, float z, int width, int height,
                     float u1, float v1, float u2, float v2) {
        var matrix = pose.last().pose();
        int right = x + width;
        int bottom = y + height;
        vertices.addVertex(matrix, x, y, z).setColor(-1).setUv(u1, v1).setLight(LightTexture.FULL_BRIGHT);
        vertices.addVertex(matrix, x, bottom, z).setColor(-1).setUv(u1, v2).setLight(LightTexture.FULL_BRIGHT);
        vertices.addVertex(matrix, right, bottom, z).setColor(-1).setUv(u2, v2).setLight(LightTexture.FULL_BRIGHT);
        vertices.addVertex(matrix, right, y, z).setColor(-1).setUv(u2, v1).setLight(LightTexture.FULL_BRIGHT);
    }
}
