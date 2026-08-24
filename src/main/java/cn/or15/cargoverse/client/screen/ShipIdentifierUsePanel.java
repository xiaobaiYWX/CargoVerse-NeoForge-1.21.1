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
    private record Line(String text, int color) {}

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
        CargoCompactText.draw(graphics, font, text("label.details"), USE_DETAIL_X, 20, 0xFFFFFF, false);
        CargoCompactText.draw(graphics, font, text("label.cargo_model"), USE_MODEL_X, 20, 0xFFFFFF, false);
        CargoCompactText.draw(graphics, font, text("label.available_cargo"), USE_LIST_X, 20, 0xFFFFFF, false);
        drawDetails(graphics, font, left, top, mouseX, mouseY);
        drawModel(graphics, font, left, top);
        drawAcceptedTypes(graphics, font, left, top, mouseX, mouseY);
        drawList(graphics, font);
    }

    boolean isDescriptionArea(double mouseX, double mouseY, int left, int top) {
        return this.state.description().contains(mouseX, mouseY, left, top,
            USE_MODEL_X, USE_MODEL_Y + USE_MODEL_H - 85, USE_MODEL_W, 85);
    }

    void scrollDescription(Font font, double scrollY) {
        PreviewEntry selected = this.state.selectedPreview();
        if (selected != null) this.state.description().scroll(font,
            selected.snapshot().cargoDescription(), USE_MODEL_W - 10, 7, scrollY);
    }

    private void drawList(GuiGraphics graphics, Font font) {
        CargoScreenLayout.Rect list = CargoScreenLayout.fillArea(USE_LIST_X, USE_LIST_Y, USE_LIST_W, USE_LIST_H);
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
            CargoCompactText.draw(graphics, font, trim(font, entry.title(), list.width() - 12), list.x() + 6, y + 4, primary, false);
            CargoPricePreview price = entry.pricePreview() == null ? CargoPricePreview.EMPTY : entry.pricePreview();
            CargoCompactText.draw(graphics, font, trim(font, priceText(LANG, price.currencyId(), price.currentPrice()), list.width() - 12),
                list.x() + 6, y + 16, secondary, false);
        }
    }

    private void drawModel(GuiGraphics graphics, Font font, int left, int top) {
        CargoScreenLayout.Rect model = CargoScreenLayout.contentArea(USE_MODEL_X, USE_MODEL_Y, USE_MODEL_W, USE_MODEL_H, 5, 5);
        PreviewEntry selected = this.state.selectedPreview();
        if (selected == null) {
            CargoCompactText.draw(graphics, font, text("label.no_cargo_selected"), model.x(), model.y() + model.height() / 2, 0xD0D0D0, false);
            drawFeedback(graphics, font);
            return;
        }
        int infoY = model.y() + model.height() - 80;
        CargoModelPreviewPanel.render(graphics, font, this.menu.getStructurePreview(selected.cargoDefinitionId()),
            model, model.y() + CARGO_PREVIEW_Y_OFFSET, Math.max(90, infoY - model.y() - 8) + 15,
            0xD0D0D0, text("label.preview_unavailable"), CARGO_PREVIEW_SCALE_MULTIPLIER, left, top);
        this.state.description().render(graphics, font, selected.snapshot().cargoDescription(),
            model.x(), infoY, model.width(), 7);
        drawFeedback(graphics, font);
    }

    private void drawAcceptedTypes(GuiGraphics graphics, Font font, int left, int top, int mouseX, int mouseY) {
        CargoScreenLayout.Rect panel = CargoScreenLayout.contentArea(
            USE_MODEL_X, USE_ACCEPTED_TYPES_Y, USE_MODEL_W, USE_ACCEPTED_TYPES_H, 6, 2);
        this.tooltips.setCargoType(CargoTypeIconPanel.render(graphics, font,
            Component.literal(text("label.accepted_cargo_types")), Component.literal(text("detail.none")),
            this.menu.getAcceptedCargoTypes(), panel.x(), panel.y(), panel.width(), mouseX - left, mouseY - top));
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
        CargoScreenLayout.Rect area = CargoScreenLayout.contentArea(USE_DETAIL_X, USE_DETAIL_Y, USE_DETAIL_W, USE_DETAIL_H, 6, 6);
        PreviewEntry selected = this.state.selectedPreview();
        if (selected == null) {
            CargoCompactText.draw(graphics, font, text("label.no_cargo_selected"), area.x(), area.y(), 0xD0D0D0, false);
            CargoCompactText.draw(graphics, font, trim(font, text("footer.tradePointId", tradePointLabel()), area.width()),
                area.x(), area.y() + 20, 0xF2F2F2, false);
            return;
        }
        CargoDisplayInfo info = CargoDisplayInfo.fromSnapshot(selected.shipId(), selected.cargoDefinitionId(),
            selected.snapshot(), "active", 0.0D, 0.0D, -1.0D, 0L);
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(text("detail.name", selected.title().isBlank() ? info.title() : selected.title()), 0xFFDFAF));
        int cargoTypeY = area.y() + 15;
        lines.add(new Line("", 0)); lines.add(new Line("", 0));
        int adjustedStart = lines.size();
        lines.add(new Line(text("detail.cargo_level", selected.cargoLevel().isBlank() ? info.cargoLevel() : selected.cargoLevel()), 0x9ED9E8));
        lines.add(new Line(text("detail.cargo_units", info.cargoUnits()), 0x9ED9E8));
        lines.add(new Line(text("detail.weight", CargoMassFormatter.format(info.mass())), 0x9ED9E8));
        lines.add(new Line(text("detail.max_owned", info.maxOwned()), 0xC7D7E5));
        if (info.hasIntegrity()) lines.add(new Line(text("detail.max_integrity", info.maxIntegrity()), 0x8ED081));
        int affixY = area.y() + lines.size() * 12;
        lines.add(new Line("", 0)); lines.add(new Line("", 0)); lines.add(new Line("", 0));
        int priceStart = lines.size();
        List<String> prices = previewLines(selected.pricePreview());
        for (int i = 0; i < prices.size(); i++) lines.add(new Line(prices.get(i),
            i == 0 ? 0xFFD166 : i == 1 ? marketDeltaColor(selected.pricePreview()) : 0x8ED081));
        lines.add(new Line("", 0));
        lines.add(new Line(text("detail.ship_id", selected.isAvailable() ? selected.shipId() : "-"), 0xC7D7E5));
        lines.add(new Line(text("footer.tradePointId", tradePointLabel()), 0x75C9FF));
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
    }

    private List<String> previewLines(CargoPricePreview preview) {
        CargoPricePreview safe = preview == null ? CargoPricePreview.EMPTY : preview;
        List<String> lines = new ArrayList<>();
        lines.add(text("preview.current_price", priceText(LANG, safe.currencyId(), safe.currentPrice())));
        lines.add(text("preview.market_delta", deltaText(safe)));
        if (safe.integrityRatio() >= 0.0D) lines.add(text("preview.integrity", Math.round(safe.integrityRatio() * 100.0D)));
        if (safe.invalid()) lines.add(text("preview.invalid", safe.invalidReason()));
        return lines;
    }

    private String tradePointLabel() {
        String id = safe(this.menu.getTradePointId());
        return id.isBlank() ? this.menu.getBlockPos().getX() + "," + this.menu.getBlockPos().getY() + "," + this.menu.getBlockPos().getZ() : id;
    }

    private static String text(String key, Object... args) { return CargoTerminalScreenSupport.text(LANG, key, args); }
}
