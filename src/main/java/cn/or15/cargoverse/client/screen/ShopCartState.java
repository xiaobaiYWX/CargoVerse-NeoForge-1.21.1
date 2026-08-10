package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.ShopTerminalMenu;
import cn.or15.cargoverse.shop.ShopCheckoutHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ShopCartState {
    static final int MAX_VISUAL_ICONS = 32;
    private final Map<String, Integer> quantities = new LinkedHashMap<>();
    private final List<VisualIcon> visualIcons = new ArrayList<>();
    private int nextVisualSlot;

    boolean isEmpty() { return quantities.isEmpty(); }
    Map<String, Integer> quantities() { return Collections.unmodifiableMap(quantities); }
    List<VisualIcon> visualIcons() { return List.copyOf(visualIcons); }
    int units(String commodityId) { return quantities.getOrDefault(commodityId, 0); }

    void add(ShopTerminalMenu.CommodityEntry entry, int units) {
        quantities.merge(entry.id(), units, Integer::sum);
        int count = Math.min(MAX_VISUAL_ICONS - visualIcons.size(), Math.max(0, entry.count() * units));
        for (int i = 0; i < count; i++) visualIcons.add(new VisualIcon(entry.id(), nextVisualSlot++));
    }

    void remove(String commodityId) {
        if (quantities.remove(commodityId) != null) visualIcons.removeIf(icon -> icon.commodityId().equals(commodityId));
    }

    void clear() { quantities.clear(); visualIcons.clear(); }

    List<ShopCheckoutHelper.CartLine> checkoutLines() {
        return quantities.entrySet().stream().map(entry -> new ShopCheckoutHelper.CartLine(entry.getKey(), entry.getValue())).toList();
    }

    record VisualIcon(String commodityId, int slot) {}
}
