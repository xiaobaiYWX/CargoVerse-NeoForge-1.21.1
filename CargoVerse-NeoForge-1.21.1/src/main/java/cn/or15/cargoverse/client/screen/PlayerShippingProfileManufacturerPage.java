package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.player.PlayerShippingProfileManufacturerData;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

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
            drawRotatedTexture(canvas, visual.logo(), 35, 25, 72, 59, -5.0F);
            drawRotatedTexture(canvas, visual.wordmark(), 88, 53, 83, 29, 8.0F);
        }
        String name = visual != null ? visual.englishName() : manufacturer.code();
        canvas.drawFittedAtCenter(Component.literal(name), 35, 80, 66, 10, NAME_SCALE, 0.43F, COLOR);
        canvas.drawFittedAtCenter(Component.literal(manufacturer.code()).withStyle(ChatFormatting.BOLD),
            18, 72, 38, 14, MANUFACTURER_CODE_SCALE, 0.65F, COLOR);

        canvas.drawFittedParagraph(manufacturer.description(), 8, 86, 114, 60, DESCRIPTION_SCALE, 0.42F, COLOR);

        Component progress = Component.translatable(LANG + "progress",
            formatNumber(manufacturer.reputationPoints()),
            formatNumber(manufacturer.nextLevelPoints()));
        Component relationship = Component.translatable(LANG + "relationship",
            manufacturer.relationship());
        canvas.drawFittedAtCenter(Component.translatable(LANG + "level_heading"), 65, 151, 46, 12,
            LEVEL_HEADING_SCALE, 0.48F, COLOR);
        canvas.drawFitted(progress, 13, 164, 65, 12, STATUS_SCALE, 0.42F, COLOR);
        canvas.drawFittedParagraph(relationship, 13, 179, 65, 14, STATUS_SCALE, 0.42F, COLOR);
        canvas.drawFittedAtCenter(Component.literal(Integer.toString(manufacturer.reputationLevel())),
            96, 178, 32, 22, 2.1F, 1.0F, COLOR);
    }

    private static void drawRotatedTexture(
        PlayerShippingProfileContent.PageCanvas canvas,
        PlayerShippingProfileManufacturerVisuals.Region region,
        int centerX, int centerY, int maximumWidth, int maximumHeight,
        float rotation) {
        float scale = Math.min(maximumWidth / (float) region.width(),
            maximumHeight / (float) region.height());
        int width = Math.max(1, Math.round(region.width() * scale));
        int height = Math.max(1, Math.round(region.height() * scale));
        GuiGraphics graphics = canvas.graphics();
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(canvas.screenX(centerX),
                canvas.screenY(centerY), 0.0F);
            graphics.pose().mulPose(Axis.ZP.rotationDegrees(rotation));
            int atlasSize = PlayerShippingProfileManufacturerVisuals.ATLAS_SIZE;
            graphics.blit(PlayerShippingProfileManufacturerVisuals.ATLAS,
                -width / 2, -height / 2, width, height, region.u(), region.v(),
                region.width(), region.height(), atlasSize, atlasSize);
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
