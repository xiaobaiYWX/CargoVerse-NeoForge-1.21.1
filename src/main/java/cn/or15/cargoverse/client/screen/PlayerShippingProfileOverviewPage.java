package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.network.chat.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** First chapter, first sub-page section headings. */
final class PlayerShippingProfileOverviewPage {
    private static final String LANG =
        "screen.cargoverse.player_shipping_profile.overview.";
    private static final int HEADING_COLOR = 0xFF70451F;
    private static final float SMALL_TEXT_SCALE = 0.5F;
    private static final float VALUE_TEXT_SCALE = 0.55F;
    private static final DateTimeFormatter DATE_FORMAT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd")
            .withZone(ZoneId.systemDefault());

    private PlayerShippingProfileOverviewPage() {
    }

    static void renderLeft(PlayerShippingProfileContent.PageCanvas canvas,
                           PlayerShippingProfileViewData profile) {
        heading(canvas, "profile", 0, 4);
        smallText(canvas, "license_id", 62, 24);
        smallText(canvas, "license_type", 62, 41);
        smallText(canvas, "registered_port", 62, 60);
        heading(canvas, "driver_information", 1, 79);
        smallText(canvas, "driver_name", 18, 96);
        smallText(canvas, "driver_uuid", 18, 105);
        smallText(canvas, "registration_date", 18, 114);
        smallText(canvas, "license_validity", 18, 123);
        heading(canvas, "dispatch_points", 1, 146);
        if (profile.registered()) {
            renderRegisteredProfile(canvas, profile);
        }
    }

    static void renderRight(PlayerShippingProfileContent.PageCanvas canvas,
                            PlayerShippingProfileViewData profile) {
        heading(canvas, "license_level", 0, 4);
        PlayerShippingProfileLicenseStampRenderer.render(canvas, profile);
        PlayerShippingProfileLicenseProgressRenderer.render(canvas, profile);
        heading(canvas, "shipping_data", 0, 110);
        PlayerShippingProfileRadarRenderer.render(canvas, profile);
    }

    private static void heading(PlayerShippingProfileContent.PageCanvas canvas,
                                String key, int x, int y) {
        canvas.drawCentered(Component.translatable(LANG + key), x, y,
            HEADING_COLOR);
    }

    private static void smallText(PlayerShippingProfileContent.PageCanvas canvas,
                                  String key, int x, int y) {
        canvas.drawScaled(Component.translatable(LANG + key), x, y,
            SMALL_TEXT_SCALE, HEADING_COLOR);
    }

    private static void renderRegisteredProfile(
        PlayerShippingProfileContent.PageCanvas canvas,
        PlayerShippingProfileViewData profile) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            PlayerFaceRenderer.draw(canvas.graphics(),
                minecraft.player.getSkin().texture(), canvas.screenX(16),
                canvas.screenY(32), 32);
        }

        valueCentered(canvas, profile.licenseId(), 85, 32,
            VALUE_TEXT_SCALE);
        valueCentered(canvas, profile.licenseType(), 93, 49,
            VALUE_TEXT_SCALE);
        valueCentered(canvas, profile.registeredPort(), 85, 66,
            VALUE_TEXT_SCALE);
        value(canvas, profile.driverName(), 63, 96, VALUE_TEXT_SCALE);
        value(canvas, profile.playerId().toString(), 63, 105, 0.25F);
        value(canvas, DATE_FORMAT.format(Instant.ofEpochMilli(
            profile.registeredAtEpochMillis())), 63, 114, VALUE_TEXT_SCALE);
        Component validity = profile.licenseValidUntilEpochMillis() <= 0L
            ? Component.translatable(LANG + "permanent")
            : Component.literal(DATE_FORMAT.format(Instant.ofEpochMilli(
                profile.licenseValidUntilEpochMillis())));
        canvas.drawScaled(validity, 63, 123, VALUE_TEXT_SCALE,
            HEADING_COLOR);
        valueCentered(canvas, String.format(Locale.ROOT, "%03d",
            profile.remainingDispatchPoints()), 92, 167, 2.0F);
    }

    private static void value(PlayerShippingProfileContent.PageCanvas canvas,
                              String value, int x, int y, float scale) {
        canvas.drawScaled(Component.literal(value), x, y, scale,
            HEADING_COLOR);
    }

    private static void valueCentered(
        PlayerShippingProfileContent.PageCanvas canvas, String value,
        int centerX, int y, float scale) {
        canvas.drawScaledCenteredAt(Component.literal(value), centerX, y,
            scale, HEADING_COLOR);
    }
}
