package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.CargoDisplayInfo;
import cn.or15.cargoverse.menu.ShippingTerminalMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class ShippingCargoListPanel {
    enum SortMode { STATUS, PRICE, TYPE, LEVEL }

    private final List<ShippingTerminalMenu.CargoEntry> entries = new ArrayList<>();
    private int selectedIndex = -1;
    private int scrollOffset;
    private SortMode sortMode = SortMode.STATUS;

    void rebuild(List<ShippingTerminalMenu.CargoEntry> source) {
        entries.clear();
        entries.addAll(source);
        Comparator<ShippingTerminalMenu.CargoEntry> comparator = switch (sortMode) {
            case STATUS -> Comparator.comparing(ShippingTerminalMenu.CargoEntry::status).thenComparingLong(ShippingTerminalMenu.CargoEntry::cargoBoxId);
            case PRICE -> Comparator.comparingInt(ShippingTerminalMenu.CargoEntry::purchasePrice).reversed();
            case TYPE -> Comparator.comparing(ShippingTerminalMenu.CargoEntry::cargoType).thenComparing(ShippingTerminalMenu.CargoEntry::title);
            case LEVEL -> Comparator.comparingInt((ShippingTerminalMenu.CargoEntry entry) -> levelRank(entry.cargoLevel())).reversed();
        };
        entries.sort(comparator);
        selectedIndex = entries.isEmpty() ? -1 : Mth.clamp(selectedIndex, 0, entries.size() - 1);
        clampScroll();
    }

    void sortBy(SortMode mode, List<ShippingTerminalMenu.CargoEntry> source) {
        sortMode = mode == null ? SortMode.STATUS : mode;
        rebuild(source);
    }

    ShippingTerminalMenu.CargoEntry selectedEntry() {
        return selectedIndex >= 0 && selectedIndex < entries.size() ? entries.get(selectedIndex) : null;
    }

    boolean selectAt(int localX, int localY) {
        CargoScreenLayout.Rect area = listArea();
        if (!area.contains(localX, localY)) return false;
        int index = scrollOffset + (localY - area.y()) / ShippingTerminalLayout.ROW_HEIGHT;
        if (index < 0 || index >= entries.size()) return false;
        selectedIndex = index;
        return true;
    }

    boolean scrollAt(int localX, int localY, double delta) {
        if (!listArea().contains(localX, localY)) return false;
        scrollOffset -= (int) Math.signum(delta);
        clampScroll();
        return true;
    }

    void remove(long cargoBoxId) {
        entries.removeIf(entry -> entry.cargoBoxId() == cargoBoxId);
        selectedIndex = entries.isEmpty() ? -1 : Mth.clamp(selectedIndex, 0, entries.size() - 1);
        clampScroll();
    }

    void render(GuiGraphics graphics, Font font, int screenLeft, int screenTop) {
        CargoScreenLayout.Rect area = listArea();
        if (entries.isEmpty()) {
            CargoEmptyState.render(graphics, font, area.x(), area.y(), area.width(), area.height());
            return;
        }
        int rows = Math.max(1, area.height() / ShippingTerminalLayout.ROW_HEIGHT);
        for (int row = 0; row < rows; row++) {
            int index = scrollOffset + row;
            int y = area.y() + row * ShippingTerminalLayout.ROW_HEIGHT;
            boolean selected = index == selectedIndex;
            if (selected) graphics.fill(area.x(), y - 1, area.x() + area.width(), y + ShippingTerminalLayout.ROW_HEIGHT - 2, 0x884E91F2);
            if (index >= entries.size()) continue;
            CargoDisplayInfo info = displayInfo(entries.get(index));
            int width = area.width() - 6;
            CargoScrollingText.draw(graphics, font, info.title(), area.x() + 3, y + 1, width,
                selected ? 0xFFFFFF : 0xE8E8E8, false, screenLeft, screenTop);
            CargoCompactText.draw(graphics, font, trim(font, text("list.level_price", info.cargoLevel(), priceText(info)), width), area.x() + 3, y + 11, selected ? 0xE6D38B : 0xC7B071, false);
            boolean invalid = "invalid".equalsIgnoreCase(info.status());
            CargoCompactText.draw(graphics, font, trim(font, text(invalid ? "status.invalid" : "status.active"), width), area.x() + 3, y + 21, invalid ? 0xFF7A7A : 0x8ED081, false);
        }
    }

    static CargoDisplayInfo displayInfo(ShippingTerminalMenu.CargoEntry entry) {
        if (entry == null) return CargoDisplayInfo.empty();
        return CargoDisplayInfo.fromSnapshot(entry.cargoBoxId(), entry.cargoDefinitionId(), entry.snapshot(), entry.status(),
            entry.integrity(), entry.maxIntegrity(), entry.integrityRatio(), entry.spawnGameTime());
    }

    static String priceText(CargoDisplayInfo info) {
        if (info.purchasePrice() <= 0) return text("value.free");
        String currency = CargoDisplayInfo.currencyName(info.purchaseCurrencyId());
        return currency.isBlank() ? String.valueOf(info.purchasePrice()) : currency + " x" + info.purchasePrice();
    }

    private CargoScreenLayout.Rect listArea() {
        return CargoScreenLayout.fillArea(ShippingTerminalLayout.LIST_X, ShippingTerminalLayout.LIST_Y,
            ShippingTerminalLayout.LIST_W, ShippingTerminalLayout.LIST_H);
    }

    private void clampScroll() {
        int rows = Math.max(1, listArea().height() / ShippingTerminalLayout.ROW_HEIGHT);
        scrollOffset = Mth.clamp(scrollOffset, 0, Math.max(0, entries.size() - rows));
    }

    private static String trim(Font font, String value, int width) {
        return CargoCompactText.trim(font, value, width);
    }

    private static String text(String key, Object... args) {
        return Component.translatable("screen.cargoverse.shipping_terminal." + key, args).getString();
    }

    private static int levelRank(String level) {
        return switch (level == null ? "" : level) { case "SP" -> 5; case "XL" -> 4; case "X" -> 3; case "L" -> 2; case "M" -> 1; default -> 0; };
    }
}
