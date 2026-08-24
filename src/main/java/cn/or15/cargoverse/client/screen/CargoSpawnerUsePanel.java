package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.CargoDisplayInfo;
import cn.or15.cargoverse.cargo.CargoInstanceSnapshot;
import cn.or15.cargoverse.cargo.CargoMassFormatter;
import cn.or15.cargoverse.menu.CargoPricePreview;
import cn.or15.cargoverse.menu.CargoSpawnerMenu;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

import cn.or15.cargoverse.client.screen.CargoSpawnerListItems.TaskListEntry;
import cn.or15.cargoverse.client.screen.CargoSpawnerPurchasePolicy.LockState;

import static cn.or15.cargoverse.client.screen.CargoSpawnerScreenLayout.*;
import static cn.or15.cargoverse.client.screen.CargoTerminalScreenSupport.*;

/** Complete use-mode view for available cargo, model, details, stock, and tooltips. */
final class CargoSpawnerUsePanel {
    private static final String LANG = "screen.cargoverse.buy_terminal.";
    private static final ResourceLocation SOLD_OUT = ResourceLocation.fromNamespaceAndPath(
        "cargoverse", "textures/gui/buy_terminal/sold_out.png");
    private record Line(String text, int color) {}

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
        CargoCompactText.draw(graphics, font, text("label.details"), USE_DETAIL_X, 20, 0xFFFFFF, false);
        CargoCompactText.draw(graphics, font, text("label.cargo_model"), USE_MODEL_X, 20, 0xFFFFFF, false);
        CargoCompactText.draw(graphics, font, text("label.available_cargo"), USE_LIST_X, 20, 0xFFFFFF, false);
        drawDetails(graphics, font, left, top, mouseX, mouseY);
        drawModel(graphics, font, left, top);
        drawSellableTypes(graphics, font, left, top, mouseX, mouseY);
        drawList(graphics, font, left, top, mouseX, mouseY);
    }

    boolean isDescriptionArea(double mouseX, double mouseY, int left, int top) {
        return this.state.description().contains(mouseX, mouseY, left, top,
            USE_MODEL_X, USE_MODEL_Y + USE_MODEL_H - 85, USE_MODEL_W, 85);
    }

    void scrollDescription(Font font, double scrollY) {
        TaskListEntry selected = this.state.selectedDisplayed();
        if (selected != null) this.state.description().scroll(font, snapshot(selected).cargoDescription(),
            USE_MODEL_W - 10, 7, scrollY);
    }

    private void drawList(GuiGraphics graphics, Font font, int left, int top, int mouseX, int mouseY) {
        CargoScreenLayout.Rect area = CargoScreenLayout.fillArea(USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
        int rows = Math.max(1, Math.min(USE_ROWS_VISIBLE, area.height() / USE_ROW_H));
        for (int row = 0; row < rows; row++) {
            int index = this.state.useScroll().offset() + row;
            int y = area.y() + row * USE_ROW_H;
            boolean selected = index == this.state.selectedDisplayedIndex();
            if (selected) graphics.fill(area.x(), y, area.x() + area.width(), y + USE_ROW_H - 2, 0xFF355A8A);
            if (index >= this.state.displayed().size()) continue;
            TaskListEntry entry = this.state.displayed().get(index);
            LockState lock = CargoSpawnerPurchasePolicy.evaluate(this.menu, entry);
            int width = area.width() - 40;
            CargoCompactText.draw(graphics, font, trim(font, entry.title(), width), area.x() + 6, y + 3,
                lock.locked() ? 0xFF999999 : 0xFFF2F2F2, false);
            CargoCompactText.draw(graphics, font, trim(font, saleText(entry.pricePreview()), width), area.x() + 6, y + 14,
                lock.insufficientFunds() ? 0xFFE06D6D : lock.locked() ? 0xFF858585 : selected ? 0xFFFFE08A : 0xFFD8B85C, false);
            if (!lock.reason().isBlank()) CargoCompactText.draw(graphics, font, trim(font, lock.reason(), width),
                area.x() + 6, y + 25, 0xFF8A8A8A, false);
            RenderSystem.setShaderColor(1, 1, 1, lock.locked() ? 0.42F : 1);
            this.tooltips.setCargoType(CargoTypeIconRenderer.render(graphics,
                List.of(this.menu.getCargoType(entry.saleSlotKey())), area.x() + area.width() - 25,
                y + 9, 21, mouseX - left, mouseY - top));
            RenderSystem.setShaderColor(1, 1, 1, 1);
            if (lock.soldOut()) graphics.blit(SOLD_OUT, area.x() + (area.width() - 48) / 2,
                y + 10, 48, 16, 0.0F, 0.0F, 48, 16, 48, 16);
        }
    }

    private void drawModel(GuiGraphics graphics, Font font, int left, int top) {
        CargoScreenLayout.Rect area = CargoScreenLayout.contentArea(USE_MODEL_X, USE_MODEL_Y, USE_MODEL_W, USE_MODEL_H, 5, 5);
        TaskListEntry selected = this.state.selectedDisplayed();
        if (selected == null) {
            CargoCompactText.draw(graphics, font, text("label.no_cargo_selected"), area.x(), area.y() + area.height() / 2, 0xD0D0D0, false);
            return;
        }
        int infoY = area.y() + area.height() - 80;
        CargoModelPreviewPanel.render(graphics, font, this.menu.getStructurePreview(selected.saleSlotKey()),
            area, area.y() + CARGO_PREVIEW_Y_OFFSET, Math.max(90, infoY - area.y() - 8) + 15,
            0xD0D0D0, text("label.preview_unavailable"), CARGO_PREVIEW_SCALE_MULTIPLIER, left, top);
        this.state.description().render(graphics, font, snapshot(selected).cargoDescription(),
            area.x(), infoY, area.width(), 7);
    }

    private void drawSellableTypes(GuiGraphics graphics, Font font, int left, int top, int mouseX, int mouseY) {
        CargoScreenLayout.Rect area = CargoScreenLayout.contentArea(
            USE_MODEL_X, USE_SELLABLE_TYPES_Y, USE_MODEL_W, USE_SELLABLE_TYPES_H, 6, 2);
        this.tooltips.setCargoType(CargoTypeIconPanel.render(graphics, font,
            Component.literal(text("label.sellable_cargo_types")), Component.literal(text("detail.none")),
            this.menu.getSellableCargoTypes(), area.x(), area.y(), area.width(), mouseX - left, mouseY - top));
    }

    private void drawDetails(GuiGraphics graphics, Font font, int left, int top, int mouseX, int mouseY) {
        CargoScreenLayout.Rect area = CargoScreenLayout.contentArea(USE_DETAIL_X, USE_DETAIL_Y, USE_DETAIL_W, USE_DETAIL_H, 6, 6);
        TaskListEntry selected = this.state.selectedDisplayed();
        if (selected == null) {
            CargoCompactText.draw(graphics, font, text("label.no_cargo_selected"), area.x(), area.y(), 0xD0D0D0, false);
            String tradePoint = safe(this.menu.getTradePointId());
            CargoCompactText.draw(graphics, font, trim(font, text("detail.tradePointId", tradePoint.isBlank() ? "-" : tradePoint), area.width()),
                area.x(), area.y() + 20, 0xF2F2F2, false);
            return;
        }
        CargoDisplayInfo info = displayInfo(selected);
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(text("detail.name", info.title().isBlank() ? selected.title() : info.title()), 0xFFDFAF));
        int cargoTypeY = area.y() + 15;
        lines.add(new Line("", 0)); lines.add(new Line("", 0));
        int adjustedStart = lines.size();
        lines.add(new Line(text("detail.cargo_level", info.cargoLevel()), 0x9ED9E8));
        lines.add(new Line(text("detail.cargo_units", info.cargoUnits()), 0x9ED9E8));
        lines.add(new Line(text("detail.weight", CargoMassFormatter.format(info.mass())), 0x9ED9E8));
        lines.add(new Line(text("detail.max_owned", info.maxOwned()), 0xC7D7E5));
        if (info.hasIntegrity()) lines.add(new Line(text("detail.max_integrity", info.maxIntegrity()), 0x8ED081));
        int affixY = area.y() + lines.size() * 12;
        lines.add(new Line("", 0)); lines.add(new Line("", 0)); lines.add(new Line("", 0));
        int priceStart = lines.size();
        lines.add(new Line(text("detail.current_sell_price", saleText(selected.pricePreview())), 0xFFD166));
        lines.add(new Line(text("detail.market_delta", deltaText(selected.pricePreview())), marketDeltaColor(selected.pricePreview())));
        lines.add(new Line(text("detail.stock_remaining", selected.remainingStock() < 0 ? text("value.infinite") : selected.remainingStock()), 0xE7C77A));
        int y = area.y();
        for (int i = 0; i < lines.size() && y <= area.y() + area.height() - 9; i++, y += 12) {
            Line line = lines.get(i);
            if (!line.text().isBlank()) CargoCompactText.draw(graphics, font, trim(font, line.text(), area.width()), area.x(),
                y - (i >= adjustedStart ? 3 : 0) - (i >= priceStart ? 12 : 0), line.color(), false);
        }
        String cargoLabel = text("detail.cargo_type", "");
        CargoCompactText.draw(graphics, font, cargoLabel, area.x(), cargoTypeY, 0x9ED9E8, false);
        this.tooltips.setCargoType(CargoTypeIconRenderer.render(graphics, List.of(info.cargoType()),
            area.x() + CargoCompactText.width(font, cargoLabel) + 2, cargoTypeY - 4, 21, mouseX - left, mouseY - top));
        this.tooltips.setAffix(CargoAffixIconRenderer.render(graphics, font, text("detail.affixes", ""),
            text("detail.none"), info.affixIds(), info.affixNameKeys(), area.x(), affixY - 3,
            mouseX - left, mouseY - top, 0xC8A8FF));
        CargoStockPanel.render(graphics, selected.remainingStock(), area.x() + 1,
            Math.max(y + 2, area.y() + area.height() - 71) - 21);
    }

    private CargoInstanceSnapshot snapshot(TaskListEntry entry) { return CargoSpawnerPurchasePolicy.snapshot(this.menu, entry); }
    private CargoDisplayInfo displayInfo(TaskListEntry entry) {
        CargoInstanceSnapshot snapshot = snapshot(entry);
        return CargoDisplayInfo.fromSnapshot(-1L, entry == null ? "" : entry.cargoDefinitionId(), snapshot,
            "active", snapshot.maxIntegrity(), snapshot.maxIntegrity(), snapshot.maxIntegrity() > 0 ? 1 : -1, 0L);
    }
    private static String saleText(CargoPricePreview preview) {
        CargoPricePreview safe = preview == null ? CargoPricePreview.EMPTY : preview;
        return priceText(LANG, safe.currencyId(), safe.currentPrice());
    }
    private static String text(String key, Object... args) { return CargoTerminalScreenSupport.text(LANG, key, args); }
}
