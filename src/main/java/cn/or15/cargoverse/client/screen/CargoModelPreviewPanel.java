package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.preview.CargoStructurePreview;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Renders a clipped cargo model preview with consistent fallback behavior. */
final class CargoModelPreviewPanel {
    private CargoModelPreviewPanel() {}

    static void render(GuiGraphics graphics, Font font, CargoStructurePreviewSnapshot snapshot,
                       CargoScreenLayout.Rect area, int previewY, int previewHeight,
                       int color, String unavailableText, float scale,
                       int screenLeft, int screenTop) {
        CargoStructurePreview.draw(graphics, font, snapshot, area.x(), previewY, area.width(),
            previewHeight, color, unavailableText, scale, screenLeft + area.x(), screenTop + previewY);
    }
}
