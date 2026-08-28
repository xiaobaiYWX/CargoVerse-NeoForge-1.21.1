package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.CargoDisplayInfo;
import cn.or15.cargoverse.cargo.CargoDisplaySnapshot;
import cn.or15.cargoverse.menu.CargoPricePreview;
import cn.or15.cargoverse.menu.CargoSpawnerMenu;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

import cn.or15.cargoverse.client.screen.CargoSpawnerListItems.TaskListEntry;
import cn.or15.cargoverse.client.screen.CargoSpawnerPurchasePolicy.LockState;

import static cn.or15.cargoverse.client.screen.CargoSpawnerScreenLayout.*;
import static cn.or15.cargoverse.client.screen.CargoTerminalScreenSupport.*;

/** Complete use-mode view for available cargo, model, details, stock, and tooltips. */
final class CargoSpawnerUsePanel {
    private static final String LANG = "screen.cargoverse.cargo_assembly_terminal.";
    private static final ResourceLocation SOLD_OUT = ResourceLocation.fromNamespaceAndPath(
        "cargoverse", "textures/gui/cargo_assembly_terminal/sold_out.png");
    private final CargoSpawnerMenu menu;
    private final CargoSpawnerScreenState state;
    private final CargoIconTooltipState tooltips;

    CargoSpawnerUsePanel(CargoSpawnerMenu menu, CargoSpawnerScreenState state,
                         CargoIconTooltipState tooltips) {
        this.menu = menu;
        this.state = state;
        this.tooltips = tooltips;
    }

    void render(GuiGraphics graphics, Font font, int left, int top, int mouseX, int mouseY) {
        CargoCompactText.draw(graphics, font, text("label.details"), USE_DETAIL_X, 12, 0xFFFFFF, false);
        CargoCompactText.draw(graphics, font, text("label.cargo_model"), USE_MODEL_X, 12, 0xFFFFFF, false);
        CargoCompactText.draw(graphics, font, text("label.available_cargo"), USE_LIST_X, 12, 0xFFFFFF, false);
        drawDetails(graphics, font, left, top, mouseX, mouseY);
        drawModel(graphics, font, left, top);
        drawList(graphics, font, left, top, mouseX, mouseY);
    }

    boolean isDescriptionArea(double mouseX, double mouseY, int left, int top) {
        return this.state.description().contains(mouseX, mouseY, left, top,
            USE_MODEL_X, USE_MODEL_Y + USE_MODEL_H - 60, USE_MODEL_W, 60);
    }

    void scrollDescription(Font font, double scrollY) {
        TaskListEntry selected = this.state.selectedDisplayed();
        if (selected != null) this.state.description().scroll(font, snapshot(selected).cargoDescription(),
            USE_MODEL_W - 10, 5, scrollY);
    }

    private void drawList(GuiGraphics graphics, Font font, int left, int top, int mouseX, int mouseY) {
        CargoScreenLayout.Rect area = CargoScreenLayout.fillArea(USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
        if (this.state.displayed().isEmpty()) {
            CargoEmptyState.render(graphics, font, area.x(), area.y(), area.width(), area.height());
            return;
        }
        int rows = Math.max(1, Math.min(USE_ROWS_VISIBLE, area.height() / USE_ROW_H));
        for (int row = 0; row < rows; row++) {
            int index = this.state.useScroll().offset() + row;
            int y = area.y() + row * USE_ROW_H;
            boolean selected = index == this.state.selectedDisplayedIndex();
            if (selected) graphics.fill(area.x(), y, area.x() + area.width(), y + USE_ROW_H - 2, 0xFF355A8A);
            if (index >= this.state.displayed().size()) continue;
            TaskListEntry entry = this.state.displayed().get(index);
            LockState lock = CargoSpawnerPurchasePolicy.evaluate(this.menu, entry);
            int width = area.width() - 25;
            CargoScrollingText.draw(graphics, font, entry.title(), area.x() + 6, y + 3, width,
                lock.locked() ? 0xFF999999 : 0xFFF2F2F2, false, left, top);
            CargoCompactText.draw(graphics, font, trim(font, saleText(entry.pricePreview()), width), area.x() + 6, y + 14,
                lock.insufficientFunds() ? 0xFFE06D6D : lock.locked() ? 0xFF858585 : selected ? 0xFFFFE08A : 0xFFD8B85C, false);
            if (!lock.reason().isBlank()) CargoCompactText.draw(graphics, font, trim(font, lock.reason(), width),
                area.x() + 6, y + 25, 0xFF8A8A8A, false);
            RenderSystem.setShaderColor(1, 1, 1, lock.locked() ? 0.42F : 1);
            this.tooltips.setCargoGood(CargoGoodIconRenderer.render(graphics,
                List.of(this.menu.getCargoGood(entry.saleSlotKey())), area.x() + area.width() - 18,
                y + 9, 16, mouseX - left, mouseY - top));
            RenderSystem.setShaderColor(1, 1, 1, 1);
            if (lock.soldOut()) graphics.blit(SOLD_OUT, area.x() + (area.width() - 32) / 2,
                y + 12, 32, 11, 0.0F, 0.0F, 48, 16, 48, 16);
        }
    }

    private void drawModel(GuiGraphics graphics, Font font, int left, int top) {
        CargoScreenLayout.Rect area = CargoScreenLayout.contentArea(USE_MODEL_X, USE_MODEL_Y, USE_MODEL_W, USE_MODEL_H, 5, 5);
        TaskListEntry selected = this.state.selectedDisplayed();
        if (selected == null) {
            CargoEmptyState.render(graphics, font, area.x(), area.y(), area.width(), area.height());
            return;
        }
        int infoY = area.y() + area.height() - 58;
        CargoModelPreviewPanel.render(graphics, font, this.menu.getStructurePreview(selected.saleSlotKey()),
            area, area.y() + CARGO_PREVIEW_Y_OFFSET, Math.max(60, infoY - area.y() - 6) + 10,
            0xD0D0D0, text("label.preview_unavailable"), CARGO_PREVIEW_SCALE_MULTIPLIER, left, top);
        this.state.description().render(graphics, font, snapshot(selected).cargoDescription(),
            area.x(), infoY, area.width(), 5);
    }

    private void drawDetails(GuiGraphics graphics, Font font, int left, int top, int mouseX, int mouseY) {
        CargoScreenLayout.Rect area = CargoScreenLayout.contentArea(USE_DETAIL_X, USE_DETAIL_Y, USE_DETAIL_W, USE_DETAIL_H, 4, 4);
        TaskListEntry selected = this.state.selectedDisplayed();
        if (selected == null) {
            CargoEmptyState.render(graphics, font, area.x(), area.y(), area.width(), area.height());
            return;
        }
        CargoDisplayInfo info = displayInfo(selected);
        List<CargoDetailLine> lines = new ArrayList<>();
        lines.add(line("detail.name", info.title().isBlank() ? selected.title() : info.title(), 0xFFDFAF));
        lines.add(line("detail.cargo_level", info.cargoLevel(), 0x9ED9E8));
        lines.add(line("detail.cargo_units", info.cargoUnits(), 0x9ED9E8));
        lines.add(line("detail.weight", formatMultiplier(info.mass()) + " Kpg", 0x9ED9E8));
        lines.add(line("detail.max_owned", info.maxOwned(), 0xC7D7E5));
        lines.add(info.hasIntegrity()
            ? line("detail.max_integrity", info.maxIntegrity(), 0x8ED081)
            : blankLine());
        lines.add(blankLine());
        lines.add(line("detail.current_sell_price", saleText(selected.pricePreview()), 0xFFD166));
        lines.add(line("detail.stock_remaining", selected.remainingStock() < 0 ? text("value.infinite") : selected.remainingStock(), 0xE7C77A));
        int y = area.y();
        for (int i = 0; i < lines.size() && y <= area.y() + area.height() - 9; i++, y += 10) {
            CargoDetailLine line = lines.get(i);
            if (!line.isEmpty()) line.render(graphics, font, area.x(), y,
                area.width(), left, top);
        }
        CargoStockPanel.render(graphics, selected.remainingStock(), area.x() + 1,
            Math.max(y + 2, area.y() + area.height() - 49) - 15);
    }

    private CargoDisplaySnapshot snapshot(TaskListEntry entry) { return CargoSpawnerPurchasePolicy.snapshot(this.menu, entry); }
    private CargoDisplayInfo displayInfo(TaskListEntry entry) {
        CargoDisplaySnapshot snapshot = snapshot(entry);
        return CargoDisplayInfo.fromSnapshot(-1L, entry == null ? "" : entry.cargoDefinitionId(), snapshot,
            "active", snapshot.maxIntegrity(), snapshot.maxIntegrity(), snapshot.maxIntegrity() > 0 ? 1 : -1, 0L);
    }
    private static String saleText(CargoPricePreview preview) {
        CargoPricePreview safe = preview == null ? CargoPricePreview.EMPTY : preview;
        return priceText(LANG, safe.currencyId(), safe.currentPrice());
    }
    private static CargoDetailLine blankLine() { return CargoDetailLine.empty(); }
    private static CargoDetailLine line(String key, Object value, int color) {
        return CargoDetailLine.translated(LANG + key, value, color);
    }
    private static String text(String key, Object... args) { return CargoTerminalScreenSupport.text(LANG, key, args); }
}
