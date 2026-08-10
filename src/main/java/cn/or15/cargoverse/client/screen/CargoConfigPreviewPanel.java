package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;
import java.util.function.Function;

/** Shared configuration-list, model, and definition-info rendering. */
final class CargoConfigPreviewPanel {
    private CargoConfigPreviewPanel() {}

    static <T extends Item> void renderList(
        GuiGraphics graphics, Font font, List<T> entries, int offset, int selectedIndex,
        int x, int y, int width, int rowHeight, int visibleRows,
        Function<T, String> secondaryText, Function<String, String> trim
    ) {
        for (int row = 0; row < visibleRows; row++) {
            int index = offset + row;
            int rowY = y + row * rowHeight;
            boolean selected = index == selectedIndex;
            if (selected) graphics.fill(x, rowY, x + width, rowY + rowHeight - 2, 0xFF355A8A);
            if (index >= entries.size()) continue;
            T entry = entries.get(index);
            int primary = selected ? 0xFFFFFF : 0x202020;
            String secondary = secondaryText == null ? "" : secondaryText.apply(entry);
            graphics.drawString(font, trim.apply(entry.title()), x + 22,
                rowY + (secondary.isBlank() ? 5 : 3), primary, false);
            if (!secondary.isBlank()) graphics.drawString(font, secondary, x + 22, rowY + 12,
                selected ? 0xE6D38B : 0x5A4A13, false);
        }
    }

    static void renderModel(
        GuiGraphics graphics, Font font, Item selected, CargoStructurePreviewSnapshot snapshot,
        CargoScreenLayout.Rect area, int previewYOffset, int color, String noSelection,
        String unavailable, float scale, int screenLeft, int screenTop,
        Function<String, String> trim
    ) {
        if (selected == null) {
            graphics.drawString(font, noSelection, area.x(), area.y() + area.height() / 2, color, false);
            return;
        }
        int titleY = area.y() + area.height() - 12;
        int previewHeight = Math.max(80, titleY - area.y() - 4);
        int previewY = area.y() + previewYOffset;
        CargoModelPreviewPanel.render(graphics, font, snapshot, area, previewY, previewHeight,
            color, unavailable, scale, screenLeft, screenTop);
        graphics.drawString(font, trim.apply(selected.title()), area.x(), titleY, 0xFFFFFF, false);
    }

    static void renderInfo(GuiGraphics graphics, Font font, int x, int startY, int width, int height,
                           String emptyText, List<Line> lines, Function<String, String> trim) {
        if (lines == null || lines.isEmpty()) {
            graphics.drawString(font, emptyText, x, startY, 0x444444, false);
            return;
        }
        int y = startY;
        for (Line line : lines) {
            graphics.drawString(font, trim.apply(line.text()), x, y, line.color(), false);
            y += 12;
            if (y > startY + height - 20) break;
        }
    }

    interface Item {
        String cargoDefinitionId();
        String title();
    }

    record Line(String text, int color) {}
}
