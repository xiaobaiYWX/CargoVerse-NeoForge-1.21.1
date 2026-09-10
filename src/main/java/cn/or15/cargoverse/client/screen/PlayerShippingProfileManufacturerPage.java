package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.player.PlayerShippingProfileManufacturerData;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/** One discovered manufacturer on a chapter-three page. */
final class PlayerShippingProfileManufacturerPage {
    private static final String LANG =
        "screen.cargoverse.player_shipping_profile.manufacturer.";
    private static final int COLOR = 0xFF76502F;
    private static final float NAME_SCALE = 0.7F;
    private static final float DESCRIPTION_SCALE = 0.5F;
    private static final float STATUS_SCALE = 0.55F;
    private static final float LEVEL_HEADING_SCALE = 0.85F;
    private static final float MANUFACTURER_CODE_SCALE = 1.45F;
    private PlayerShippingProfileManufacturerPage() {
    }

    static void render(PlayerShippingProfileContent.PageCanvas canvas,
                       PlayerShippingProfileViewData profile, int index) {
        if (index < 0 || index >= profile.manufacturers().size()) return;
        PlayerShippingProfileManufacturerData manufacturer =
            profile.manufacturers().get(index);
        PlayerShippingProfileManufacturerVisuals.Visual visual =
            PlayerShippingProfileManufacturerVisuals.find(
                manufacturer.code());
        if (visual != null) {
            // The wordmark intentionally overlaps the logo, so the logo is
            // always rendered first.
            drawRotatedTexture(canvas, visual.logo(), visual.logoWidth(),
                visual.logoHeight(), 35, 25, 72, 59, -5.0F);
            drawRotatedTexture(canvas, visual.wordmark(),
                visual.wordmarkWidth(), visual.wordmarkHeight(), 88, 53,
                83, 29, 8.0F);
            canvas.drawScaledCenteredAt(Component.literal(visual.englishName()),
                35, 77, NAME_SCALE, COLOR);
        } else {
            canvas.drawScaledCenteredAt(Component.literal(manufacturer.code()),
                35, 77, NAME_SCALE, COLOR);
        }
        canvas.drawScaledCenteredAt(Component.literal(manufacturer.code())
                .withStyle(ChatFormatting.BOLD), 18, 65,
            MANUFACTURER_CODE_SCALE, COLOR);

        canvas.drawScaledWrapped(manufacturer.description(), 8, 85, 114, 66,
            DESCRIPTION_SCALE, COLOR);

        Component progress = Component.translatable(LANG + "progress",
            formatNumber(manufacturer.reputationPoints()),
            formatNumber(manufacturer.nextLevelPoints()));
        Component relationship = Component.translatable(LANG + "relationship",
            manufacturer.relationship());
        canvas.drawScaledCenteredAt(Component.translatable(
            LANG + "level_heading"), 65, 148, LEVEL_HEADING_SCALE, COLOR);
        canvas.drawScaled(progress, 13, 165, STATUS_SCALE, COLOR);
        canvas.drawScaledWrapped(relationship, 13, 179, 76, 14,
            STATUS_SCALE, COLOR);
        canvas.drawScaledCenteredAt(Component.literal(Integer.toString(
            manufacturer.reputationLevel())), 96, 168, 2.1F, COLOR);
    }

    private static void drawRotatedTexture(
        PlayerShippingProfileContent.PageCanvas canvas,
        ResourceLocation texture, int sourceWidth, int sourceHeight,
        int centerX, int centerY, int maximumWidth, int maximumHeight,
        float rotation) {
        float scale = Math.min(maximumWidth / (float) sourceWidth,
            maximumHeight / (float) sourceHeight);
        int width = Math.max(1, Math.round(sourceWidth * scale));
        int height = Math.max(1, Math.round(sourceHeight * scale));
        GuiGraphics graphics = canvas.graphics();
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(canvas.screenX(centerX),
                canvas.screenY(centerY), 0.0F);
            graphics.pose().mulPose(Axis.ZP.rotationDegrees(rotation));
            graphics.blit(texture, -width / 2, -height / 2, width, height,
                0.0F, 0.0F, sourceWidth, sourceHeight, sourceWidth,
                sourceHeight);
        } finally {
            graphics.pose().popPose();
        }
    }

    private static String formatNumber(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.0001D) {
            return Long.toString(Math.round(value));
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }

}
