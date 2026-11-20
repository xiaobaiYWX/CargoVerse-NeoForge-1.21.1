package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** In-book modal used to confirm irreversible cargo-container deletion. */
final class PlayerShippingProfileDeleteDialog {
    private static final int WIDTH = 220;
    private static final int HEIGHT = 94;
    private static final int BUTTON_WIDTH = 72;
    private static final int BUTTON_HEIGHT = 16;
    private static final int BUTTON_GAP = 10;
    private static final int SHADOW = 0xB0000000;
    private static final int BORDER = 0xFF4A2B18;
    private static final int INNER_BORDER = 0xFF9E6A38;
    private static final int BACKGROUND = 0xFFF0D8AA;
    private static final int TEXT = 0xFF5A351D;
    private static final int BUTTON = 0xFFE0B978;
    private static final int CONFIRM = 0xFFE69B7B;

    private PlayerShippingProfileDeleteDialog() {
    }

    static void render(GuiGraphics graphics, Font font, int screenWidth,
                       int screenHeight, int mouseX, int mouseY,
                       Component containerName) {
        Bounds bounds = bounds(screenWidth, screenHeight);
        graphics.fill(0, 0, screenWidth, screenHeight, 0x78000000);
        graphics.fill(bounds.x() + 3, bounds.y() + 3,
            bounds.right() + 3, bounds.bottom() + 3, SHADOW);
        graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(),
            BORDER);
        graphics.fill(bounds.x() + 2, bounds.y() + 2, bounds.right() - 2,
            bounds.bottom() - 2, INNER_BORDER);
        graphics.fill(bounds.x() + 3, bounds.y() + 3, bounds.right() - 3,
            bounds.bottom() - 3, BACKGROUND);

        graphics.drawCenteredString(font, Component.translatable(
                "screen.cargoverse.player_shipping_profile.cargo_delete.title"),
            bounds.centerX(), bounds.y() + 9, TEXT);
        Component message = Component.translatable(
            "screen.cargoverse.player_shipping_profile.cargo_delete.message",
            containerName);
        List<FormattedCharSequence> lines = font.split(message, WIDTH - 20);
        int lineY = bounds.y() + 25;
        for (int index = 0; index < Math.min(4, lines.size()); index++) {
            FormattedCharSequence line = lines.get(index);
            graphics.drawString(font, line,
                bounds.centerX() - font.width(line) / 2, lineY + index * 9,
                TEXT, false);
        }

        drawButton(graphics, font, confirmBounds(bounds), mouseX, mouseY,
            Component.translatable(
                "screen.cargoverse.player_shipping_profile.cargo_delete.confirm"),
            true);
        drawButton(graphics, font, cancelBounds(bounds), mouseX, mouseY,
            Component.translatable("gui.cancel"), false);
    }

    static Action actionAt(double mouseX, double mouseY, int screenWidth,
                           int screenHeight) {
        Bounds dialog = bounds(screenWidth, screenHeight);
        if (confirmBounds(dialog).contains(mouseX, mouseY)) {
            return Action.CONFIRM;
        }
        if (cancelBounds(dialog).contains(mouseX, mouseY)) {
            return Action.CANCEL;
        }
        return Action.NONE;
    }

    private static void drawButton(GuiGraphics graphics, Font font,
                                   Bounds bounds, int mouseX, int mouseY,
                                   Component label, boolean destructive) {
        boolean hovered = bounds.contains(mouseX, mouseY);
        int fill = destructive ? CONFIRM : BUTTON;
        graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(),
            fill);
        graphics.renderOutline(bounds.x(), bounds.y(), bounds.width(),
            bounds.height(), BORDER);
        graphics.drawCenteredString(font, label, bounds.centerX(),
            bounds.y() + 4, TEXT);
        GuiButtonFeedback.draw(graphics, bounds.x(), bounds.y(), bounds.width(), bounds.height(), hovered);
    }

    private static Bounds bounds(int screenWidth, int screenHeight) {
        return new Bounds((screenWidth - WIDTH) / 2,
            (screenHeight - HEIGHT) / 2, WIDTH, HEIGHT);
    }

    private static Bounds confirmBounds(Bounds dialog) {
        int combinedWidth = BUTTON_WIDTH * 2 + BUTTON_GAP;
        return new Bounds(dialog.centerX() - combinedWidth / 2,
            dialog.bottom() - BUTTON_HEIGHT - 8, BUTTON_WIDTH, BUTTON_HEIGHT);
    }

    private static Bounds cancelBounds(Bounds dialog) {
        Bounds confirm = confirmBounds(dialog);
        return new Bounds(confirm.right() + BUTTON_GAP, confirm.y(),
            BUTTON_WIDTH, BUTTON_HEIGHT);
    }

    enum Action {
        NONE,
        CONFIRM,
        CANCEL
    }

    private record Bounds(int x, int y, int width, int height) {
        int right() {
            return x + width;
        }

        int bottom() {
            return y + height;
        }

        int centerX() {
            return x + width / 2;
        }

        boolean contains(double pointX, double pointY) {
            return pointX >= x && pointX < right()
                && pointY >= y && pointY < bottom();
        }
    }
}
