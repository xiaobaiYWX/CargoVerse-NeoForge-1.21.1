package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.trade.CargoShippingLicense;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class ShippingLicensePanel {
    private static final ResourceLocation LICENSE_S = texture("license_s");
    private static final ResourceLocation LICENSE_M = texture("license_m");
    private static final ResourceLocation LICENSE_L = texture("license_l");
    private static final ResourceLocation LICENSE_X = texture("license_x");
    private static final ResourceLocation LICENSE_XL = texture("license_xl");

    void render(GuiGraphics graphics, Font font, CargoShippingLicense.Progress progress) {
        graphics.blit(icon(progress.currentLevel()), 7, 5, 40, 40, 0.0F, 0.0F, 60, 60, 60, 60);
        int x = 55, y = 23, width = 143, height = 12;
        int percent = (int) Math.round(progress.progressRatio() * 100.0D);
        CargoCompactText.draw(graphics, font, trim(font, text("license.current_progress", percent), width), x, y - 10, 0xF0F0F0, false);
        graphics.fill(x, y, x + width, y + height, 0xFFB9CDEA);
        graphics.fill(x, y, x + (int) (width * progress.progressRatio()), y + height, 0xFF4E91F2);
        String next = progress.nextLevel().isBlank() ? text("license.max_level") : text("license.next_level", progress.nextLevel(), progress.remainingScore());
        CargoCompactText.draw(graphics, font, trim(font, next, width), x, y + height + 5, 0xF0F0F0, false);
    }

    private static ResourceLocation icon(String level) {
        return switch (level == null ? "" : level) { case "M" -> LICENSE_M; case "L" -> LICENSE_L; case "X" -> LICENSE_X; case "XL" -> LICENSE_XL; default -> LICENSE_S; };
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/shipping_terminal/" + name + ".png");
    }

    private static String trim(Font font, String value, int width) { return CargoCompactText.trim(font, value, width); }
    private static String text(String key, Object... args) { return Component.translatable("screen.cargoverse.shipping_terminal." + key, args).getString(); }
}
