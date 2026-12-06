package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.player.PlayerShippingProfileViewData;

/** Draws the understated permit progress bar below the license stamps. */
final class PlayerShippingProfileLicenseProgressRenderer {
    private static final int BAR_X = 8;
    private static final int BAR_Y = 89;
    private static final int BAR_WIDTH = 116;
    private static final int BAR_HEIGHT = 9;
    private static final int BAR_COLOR = 0xFFD0AE7E;

    private PlayerShippingProfileLicenseProgressRenderer() {
    }

    static void render(PlayerShippingProfileContent.PageCanvas canvas,
                       PlayerShippingProfileViewData profile) {
        if (!profile.registered()) {
            return;
        }
        int filledWidth = (int) Math.round(
            BAR_WIDTH * profile.licenseProgressRatio());
        if (filledWidth <= 0) {
            return;
        }
        canvas.graphics().fill(canvas.screenX(BAR_X), canvas.screenY(BAR_Y),
            canvas.screenX(BAR_X + filledWidth),
            canvas.screenY(BAR_Y + BAR_HEIGHT), BAR_COLOR);
    }
}
