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
    private static final int HEADING_WIDTH = 46;
    private static final int HEADING_HEIGHT = 12;
    private static final int LICENSE_FIELD_X = 60;
    private static final int FIRST_DRIVER_ROW_Y = 95;
    private static final int DRIVER_LABEL_X = 18;
    private static final int DRIVER_LABEL_WIDTH = 35;
    private static final int DRIVER_VALUE_X = 63;
    private static final int DRIVER_VALUE_WIDTH = 62;
    private static final int DRIVER_ROW_HEIGHT = 9;
    private static final float SMALL_TEXT_SCALE = 0.5F;
    private static final float VALUE_TEXT_SCALE = 0.55F;
    private static final float MIN_FIELD_SCALE = 0.4F;
    private static final DateTimeFormatter DATE_FORMAT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd")
            .withZone(ZoneId.systemDefault());

    private PlayerShippingProfileOverviewPage() {
    }

    static void renderLeft(PlayerShippingProfileContent.PageCanvas canvas,
                           PlayerShippingProfileViewData profile) {
        heading(canvas, "profile", 65, 9);
        smallText(canvas, "license_id", LICENSE_FIELD_X, 21, 54, 7);
        smallText(canvas, "license_type", LICENSE_FIELD_X, 38, 60, 7);
        smallText(canvas, "registered_port", LICENSE_FIELD_X, 59, 54, 6);
        heading(canvas, "driver_information", 66, 83);
        driverLabel(canvas, "driver_name", 0);
        driverLabel(canvas, "driver_uuid", 1);
        driverLabel(canvas, "registration_date", 2);
        driverLabel(canvas, "license_validity", 3);
        heading(canvas, "dispatch_points", 66, 151);
        if (profile.registered()) {
            renderRegisteredProfile(canvas, profile);
        }
    }

    static void renderRight(PlayerShippingProfileContent.PageCanvas canvas,
                            PlayerShippingProfileViewData profile) {
        heading(canvas, "license_level", 65, 9);
        PlayerShippingProfileLicenseStampRenderer.render(canvas, profile);
        PlayerShippingProfileLicenseProgressRenderer.render(canvas, profile);
        heading(canvas, "shipping_data", 65, 114);
        PlayerShippingProfileRadarRenderer.render(canvas, profile);
    }

    private static void heading(PlayerShippingProfileContent.PageCanvas canvas,
                                String key, int centerX, int centerY) {
        canvas.drawFittedAtCenter(Component.translatable(LANG + key), centerX, centerY,
            HEADING_WIDTH, HEADING_HEIGHT, 1.0F, 0.52F, HEADING_COLOR);
    }

    private static void smallText(PlayerShippingProfileContent.PageCanvas canvas,
                                  String key, int x, int y, int width, int height) {
        canvas.drawFitted(Component.translatable(LANG + key), x, y, width, height,
            SMALL_TEXT_SCALE, MIN_FIELD_SCALE, HEADING_COLOR);
    }

    private static void driverLabel(PlayerShippingProfileContent.PageCanvas canvas, String key, int row) {
        smallText(canvas, key, DRIVER_LABEL_X, driverRowY(row), DRIVER_LABEL_WIDTH, DRIVER_ROW_HEIGHT);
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

        valueCentered(canvas, profile.licenseId(), 85, 34, 40, 7, VALUE_TEXT_SCALE);
        valueCentered(canvas, profile.licenseType(), 89, 50, 54, 9, VALUE_TEXT_SCALE);
        valueCentered(canvas, profile.registeredPort(), 85, 69, 50, 8, VALUE_TEXT_SCALE);
        driverValue(canvas, Component.literal(profile.driverName()), 0, VALUE_TEXT_SCALE);
        driverValue(canvas, Component.literal(profile.playerId().toString()), 1, 0.25F);
        driverValue(canvas, Component.literal(DATE_FORMAT.format(Instant.ofEpochMilli(
            profile.registeredAtEpochMillis()))), 2, VALUE_TEXT_SCALE);
        Component validity = profile.licenseValidUntilEpochMillis() <= 0L
            ? Component.translatable(LANG + "permanent")
            : Component.literal(DATE_FORMAT.format(Instant.ofEpochMilli(
                profile.licenseValidUntilEpochMillis())));
        driverValue(canvas, validity, 3, VALUE_TEXT_SCALE);
        valueCentered(canvas, String.format(Locale.ROOT, "%03d",
            profile.remainingDispatchPoints()), 92, 177, 48, 20, 2.0F);
    }

    private static void driverValue(PlayerShippingProfileContent.PageCanvas canvas,
                                    Component value, int row, float scale) {
        canvas.drawFitted(value, DRIVER_VALUE_X, driverRowY(row), DRIVER_VALUE_WIDTH, DRIVER_ROW_HEIGHT,
            scale, Math.min(scale, MIN_FIELD_SCALE), HEADING_COLOR);
    }

    private static int driverRowY(int row) {
        return FIRST_DRIVER_ROW_Y + row * DRIVER_ROW_HEIGHT;
    }

    private static void valueCentered(
        PlayerShippingProfileContent.PageCanvas canvas, String value,
        int centerX, int centerY, int width, int height, float scale) {
        canvas.drawFittedAtCenter(Component.literal(value), centerX, centerY, width, height,
            scale, MIN_FIELD_SCALE, HEADING_COLOR);
    }
}
