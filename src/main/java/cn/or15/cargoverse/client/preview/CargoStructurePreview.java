package cn.or15.cargoverse.client.preview;

import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

public final class CargoStructurePreview {
    private CargoStructurePreview() {
    }

    public static void draw(GuiGraphics graphics, Font font, CargoStructurePreviewSnapshot snapshot, int x, int y, int width, int height, int textColor, String unavailableText) {
        draw(graphics, font, snapshot, x, y, width, height, textColor, unavailableText, 1.0F);
    }

    public static void draw(GuiGraphics graphics, Font font, CargoStructurePreviewSnapshot snapshot, int x, int y, int width, int height, int textColor, String unavailableText, float scaleMultiplier) {
        draw(graphics, font, snapshot, x, y, width, height, textColor, unavailableText, scaleMultiplier, x, y);
    }

    public static void draw(GuiGraphics graphics, Font font, CargoStructurePreviewSnapshot snapshot, int x, int y, int width, int height, int textColor, String unavailableText, float scaleMultiplier, int scissorX, int scissorY) {
        draw(graphics, font, snapshot, x, y, width, height, textColor, unavailableText, scaleMultiplier,
            scissorX, scissorY, width, height);
    }

    public static void draw(GuiGraphics graphics, Font font, CargoStructurePreviewSnapshot snapshot,
                            int x, int y, int width, int height, int textColor, String unavailableText,
                            float scaleMultiplier, int scissorX, int scissorY,
                            int scissorWidth, int scissorHeight) {
        if (snapshot == null || snapshot.isEmpty()) {
            drawUnavailable(graphics, font, x, y, width, height, textColor, unavailableText);
            return;
        }

        drawSnapshot(graphics, snapshot, x, y, width, height, scaleMultiplier,
            scissorX, scissorY, scissorWidth, scissorHeight);
    }

    private static void drawSnapshot(GuiGraphics graphics, CargoStructurePreviewSnapshot snapshot,
                                     int x, int y, int width, int height, float scaleMultiplier,
                                     int scissorX, int scissorY, int scissorWidth, int scissorHeight) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return;
        }

        PoseStack pose = graphics.pose();
        float scale = fitScale(snapshot, width, height) * Math.max(0.1F, scaleMultiplier);
        float centerX = snapshot.sizeX() / 2.0F;
        float centerY = snapshot.sizeY() / 2.0F;
        float centerZ = snapshot.sizeZ() / 2.0F;

        graphics.enableScissor(scissorX, scissorY,
            scissorX + Math.max(1, scissorWidth), scissorY + Math.max(1, scissorHeight));
        try {
            pose.pushPose();
            pose.translate(x + width / 2.0F, y + height * 0.60F, 240.0F);
            pose.scale(scale, -scale, scale);
            pose.mulPose(Axis.XP.rotationDegrees(28.0F));
            pose.mulPose(Axis.YP.rotationDegrees(45.0F));
            pose.translate(-centerX, -centerY, -centerZ);

            RenderSystem.enableDepthTest();
            for (CargoStructurePreviewSnapshot.PreviewBlock block : snapshot.blocks()) {
                BlockState state = Block.stateById(block.stateId());
                if (state == null || state.isAir()) {
                    continue;
                }

                pose.pushPose();
                pose.translate(block.x(), block.y(), block.z());
                minecraft.getBlockRenderer().renderSingleBlock(state, pose, graphics.bufferSource(),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
                pose.popPose();
            }
            graphics.flush();
            RenderSystem.disableDepthTest();
            pose.popPose();
        } finally {
            graphics.disableScissor();
        }
    }

    private static float fitScale(CargoStructurePreviewSnapshot snapshot, int width, int height) {
        float horizontal = Math.max(1.0F, snapshot.sizeX() + snapshot.sizeZ());
        float vertical = Math.max(1.0F, snapshot.sizeY() + (snapshot.sizeX() + snapshot.sizeZ()) * 0.35F);
        float scaleX = (width * 0.80F) / horizontal;
        float scaleY = (height * 0.88F) / vertical;
        return Mth.clamp(Math.min(scaleX, scaleY), 2.0F, 42.0F);
    }

    private static void drawUnavailable(GuiGraphics graphics, Font font, int x, int y, int width, int height, int color, String text) {
        String safeText = text == null || text.isBlank() ? "-" : text;
        int textX = x + Math.max(0, (width - font.width(safeText)) / 2);
        int textY = y + Math.max(0, (height - 8) / 2);
        graphics.drawString(font, safeText, textX, textY, color, false);
    }
}
