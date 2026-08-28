package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.CargoDisplayInfo;
import cn.or15.cargoverse.cargo.CargoMassFormatter;
import cn.or15.cargoverse.menu.CargoPricePreview;
import cn.or15.cargoverse.menu.ShipIdentifierMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

import cn.or15.cargoverse.client.screen.ShipIdentifierListItems.PreviewEntry;

import static cn.or15.cargoverse.client.screen.CargoTerminalScreenSupport.*;
import static cn.or15.cargoverse.client.screen.ShipIdentifierScreenLayout.*;

/** Complete use-mode view: list, model, description, details, price, and icon tooltips. */
final class ShipIdentifierUsePanel {
    private static final String LANG = "screen.cargoverse.sell_terminal.";

    private final ShipIdentifierMenu menu;
    private final ShipIdentifierScreenState state;
    private final CargoIconTooltipState tooltips;

    ShipIdentifierUsePanel(ShipIdentifierMenu menu, ShipIdentifierScreenState state,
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
        drawAcceptedTypes(graphics, font, left, top, mouseX, mouseY);
        drawList(graphics, font, left, top);
    }

    boolean isDescriptionArea(double mouseX, double mouseY, int left, int top) {
        return this.state.description().contains(mouseX, mouseY, left, top,
            USE_MODEL_X, USE_MODEL_Y + USE_MODEL_H - 60, USE_MODEL_W, 60);
    }

    void scrollDescription(Font font, double scrollY) {
        PreviewEntry selected = this.state.selectedPreview();
        if (selected != null) this.state.description().scroll(font,
            selected.snapshot().cargoDescription(), USE_MODEL_W - 10, 5, scrollY);
    }

    private void drawList(GuiGraphics graphics, Font font, int left, int top) {
        CargoScreenLayout.Rect list = CargoScreenLayout.fillArea(USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
        if (this.state.previews().isEmpty()) {
            CargoEmptyState.render(graphics, font, list.x(), list.y(), list.width(), list.height());
            return;
        }
        int rows = Math.max(1, Math.min(USE_ROWS_VISIBLE, list.height() / USE_ROW_H));
        for (int row = 0; row < rows; row++) {
            int index = this.state.useScroll().offset() + row;
            int y = list.y() + row * USE_ROW_H;
            boolean selected = index == this.state.selectedPreviewIndex();
            if (selected) graphics.fill(list.x(), y, list.x() + list.width(), y + USE_ROW_H - 2, 0xFF355A8A);
            if (index >= this.state.previews().size()) continue;
            PreviewEntry entry = this.state.previews().get(index);
            int primary = entry.isAvailable() ? 0xF2F2F2 : 0x929292;
            int secondary = entry.isAvailable() ? (selected ? 0xFFE08A : 0xD8B85C) : 0x777777;
            CargoScrollingText.draw(graphics, font, entry.title(), list.x() + 6, y + 4,
                list.width() - 12, primary, false, left, top);
            CargoPricePreview price = entry.pricePreview() == null ? CargoPricePreview.EMPTY : entry.pricePreview();
            CargoCompactText.draw(graphics, font, trim(font, priceText(LANG, price.currencyId(), price.currentPrice()), list.width() - 12),
                list.x() + 6, y + 16, secondary, false);
        }
    }

    private void drawModel(GuiGraphics graphics, Font font, int left, int top) {
        CargoScreenLayout.Rect model = CargoScreenLayout.contentArea(USE_MODEL_X, USE_MODEL_Y, USE_MODEL_W, USE_MODEL_H, 5, 5);
        PreviewEntry selected = this.state.selectedPreview();
        if (selected == null) {
            CargoEmptyState.render(graphics, font, model.x(), model.y(), model.width(), model.height());
            drawFeedback(graphics, font);
            return;
        }
        int infoY = model.y() + model.height() - 58;
        CargoModelPreviewPanel.render(graphics, font, this.menu.getStructurePreview(selected.cargoDefinitionId()),
            model, model.y() + CARGO_PREVIEW_Y_OFFSET, Math.max(60, infoY - model.y() - 6) + 10,
            0xD0D0D0, text("label.preview_unavailable"), CARGO_PREVIEW_SCALE_MULTIPLIER, left, top);
        this.state.description().render(graphics, font, selected.snapshot().cargoDescription(),
            model.x(), infoY, model.width(), 5);
        drawFeedback(graphics, font);
    }

    private void drawAcceptedTypes(GuiGraphics graphics, Font font, int left, int top, int mouseX, int mouseY) {
        CargoScreenLayout.Rect panel = CargoScreenLayout.contentArea(
            USE_MODEL_X, USE_ACCEPTED_TYPES_Y, USE_MODEL_W, USE_ACCEPTED_TYPES_H, 4, 2);
        this.tooltips.setCargoGood(CargoGoodIconPanel.render(graphics, font,
            Component.literal(text("label.accepted_cargo_goods")), this.menu.getAcceptedCargoGoods(),
            panel.x(), panel.y(), panel.width(), panel.height(), mouseX - left, mouseY - top));
    }

    private void drawFeedback(GuiGraphics graphics, Font font) {
        if (this.state.feedback().isBlank()) return;
        CargoScreenLayout.Rect model = CargoScreenLayout.contentArea(USE_MODEL_X, USE_MODEL_Y, USE_MODEL_W, USE_MODEL_H, 5, 5);
        int y = model.y() + 4;
        int color = this.state.feedbackSuccess() ? 0x8ED081 : 0xFF8A8A;
        int count = 0;
        for (FormattedCharSequence line : CargoCompactText.split(font, Component.literal(this.state.feedback()), model.width() - 12)) {
            CargoCompactText.draw(graphics, font, line, model.x(), y, color, false);
            y += 12;
            if (++count >= 4) break;
        }
    }

    private void drawDetails(GuiGraphics graphics, Font font, int left, int top, int mouseX, int mouseY) {
        CargoScreenLayout.Rect area = CargoScreenLayout.contentArea(USE_DETAIL_X, USE_DETAIL_Y, USE_DETAIL_W, USE_DETAIL_H, 4, 4);
        PreviewEntry selected = this.state.selectedPreview();
        if (selected == null) {
            CargoEmptyState.render(graphics, font, area.x(), area.y(), area.width(), area.height());
            return;
        }
        CargoDisplayInfo info = CargoDisplayInfo.fromSnapshot(selected.shipId(), selected.cargoDefinitionId(),
            selected.snapshot(), "active", 0.0D, 0.0D, -1.0D, 0L);
        List<CargoDetailLine> lines = new ArrayList<>();
        lines.add(line("detail.name", selected.title().isBlank() ? info.title() : selected.title(), 0xFFDFAF));
        int cargoGoodY = area.y() + 12;
        lines.add(blankLine()); lines.add(blankLine());
        int adjustedStart = lines.size();
        lines.add(line("detail.cargo_level", selected.cargoLevel().isBlank() ? info.cargoLevel() : selected.cargoLevel(), 0x9ED9E8));
        lines.add(line("detail.cargo_units", info.cargoUnits(), 0x9ED9E8));
        lines.add(line("detail.weight", CargoMassFormatter.format(info.mass()), 0x9ED9E8));
        lines.add(line("detail.max_owned", info.maxOwned(), 0xC7D7E5));
        lines.add(info.hasIntegrity()
            ? line("detail.max_integrity", info.maxIntegrity(), 0x8ED081)
            : blankLine());
        int affixY = area.y() + lines.size() * 10;
        lines.add(blankLine()); lines.add(blankLine()); lines.add(blankLine());
        int priceStart = lines.size();
        lines.addAll(previewLines(selected.pricePreview()));
        lines.add(blankLine());
        lines.add(line("detail.ship_id", selected.isAvailable() ? selected.shipId() : "-", 0xC7D7E5));
        lines.add(line("footer.tradePointId", tradePointLabel(), 0x75C9FF));
        int y = area.y();
        for (int i = 0; i < lines.size() && y <= area.y() + area.height() - 9; i++, y += 10) {
            CargoDetailLine line = lines.get(i);
            if (!line.isEmpty()) line.render(graphics, font, area.x(),
                y - (i >= adjustedStart ? 2 : 0) - (i >= priceStart ? 10 : 0),
                area.width(), left, top);
        }
        String cargoLabel = text("detail.cargo_good", "");
        CargoCompactText.draw(graphics, font, cargoLabel, area.x(), cargoGoodY, 0x9ED9E8, false);
        this.tooltips.setCargoGood(CargoGoodIconRenderer.render(graphics, List.of(info.cargoGood()),
            area.x() + CargoCompactText.width(font, cargoLabel) + 2, cargoGoodY - 3, 16, mouseX - left, mouseY - top));
        this.tooltips.setAffix(CargoAffixIconRenderer.render(graphics, font, text("detail.affixes", ""),
            text("detail.none"), info.affixIds(), info.affixNameKeys(), area.x(), affixY - 3,
            mouseX - left, mouseY - top, 0xC8A8FF));
    }

    private List<CargoDetailLine> previewLines(CargoPricePreview preview) {
        CargoPricePreview safe = preview == null ? CargoPricePreview.EMPTY : preview;
        List<CargoDetailLine> lines = new ArrayList<>();
        lines.add(line("preview.current_price", priceText(LANG, safe.currencyId(), safe.currentPrice()), 0xFFD166));
        lines.add(line("preview.market_delta", deltaText(safe), marketDeltaColor(safe)));
        lines.add(safe.integrityRatio() >= 0.0D
            ? line("preview.integrity", Math.round(safe.integrityRatio() * 100.0D), 0x8ED081)
            : blankLine());
        if (safe.invalid()) lines.add(line("preview.invalid", safe.invalidReason(), 0x8ED081));
        return lines;
    }

    private String tradePointLabel() {
        String id = safe(this.menu.getTradePointId());
        return id.isBlank() ? this.menu.getBlockPos().getX() + "," + this.menu.getBlockPos().getY() + "," + this.menu.getBlockPos().getZ() : id;
    }

    private static CargoDetailLine blankLine() { return CargoDetailLine.empty(); }
    private static CargoDetailLine line(String key, Object value, int color) {
        return CargoDetailLine.translated(LANG + key, value, color);
    }

    private static String text(String key, Object... args) { return CargoTerminalScreenSupport.text(LANG, key, args); }
}
