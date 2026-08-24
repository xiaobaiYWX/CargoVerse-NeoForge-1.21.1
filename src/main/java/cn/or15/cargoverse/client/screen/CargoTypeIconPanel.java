package cn.or15.cargoverse.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Shared renderer for terminal panels that present cargo types as hoverable icons. */
final class CargoTypeIconPanel {
    private CargoTypeIconPanel() {
    }

    static Component render(GuiGraphics graphics, Font font, Component title,
                            List<String> cargoTypes, int x, int y, int width, int height,
                            int mouseX, int mouseY) {
        CargoCompactText.draw(graphics, font, title, x, y, 0xF2F2F2, false);
        if (cargoTypes.isEmpty()) {
            CargoEmptyState.render(graphics, font, x, y, width, height);
            return null;
        }
        return CargoTypeIconRenderer.render(graphics, cargoTypes, x, y + 13, width, mouseX, mouseY);
    }
}
