package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.CargoDisplayInfo;
import cn.or15.cargoverse.menu.CargoPricePreview;
import cn.or15.cargoverse.trade.CargoType;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.Locale;

/** Shared formatting and validated form parsing for cargo terminal screens. */
final class CargoTerminalScreenSupport {
    private CargoTerminalScreenSupport() {}

    static String value(EditBox box) { return box == null ? "" : safe(box.getValue()); }
    static String safe(String value) { return value == null ? "" : value.trim(); }
    static String trim(Font font, String text, int width) {
        String safe = text == null ? "" : text;
        return CargoCompactText.width(font, safe) <= width
            ? safe : CargoCompactText.trim(font, safe, width);
    }
    static String parseText(EditBox box, String fallback, int maxLength) {
        String value = box == null ? safe(fallback) : safe(box.getValue());
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }
    static int parseInt(EditBox box, int fallback, int min, int max) {
        if (box == null) return fallback;
        try { return Mth.clamp(Integer.parseInt(box.getValue()), min, max); }
        catch (NumberFormatException ignored) { return fallback; }
    }
    static Component tr(String prefix, String key, Object... args) {
        return Component.translatable(prefix + key, args);
    }
    static String text(String prefix, String key, Object... args) { return tr(prefix, key, args).getString(); }
    static String cargoTypeName(String cargoType) {
        String type = safe(cargoType);
        return type.isBlank() ? "-" : Component.translatable(CargoType.translationKey(type)).getString();
    }
    static String priceText(String prefix, String currencyId, int price) {
        if (price <= 0) return text(prefix, "value.free");
        String name = CargoDisplayInfo.currencyName(currencyId);
        return name.isBlank() ? String.valueOf(price) : name + " x" + price;
    }
    static String deltaText(CargoPricePreview preview) {
        int delta = preview == null ? 0 : preview.deltaPercent();
        return delta > 0 ? "+" + delta + "%" : delta + "%";
    }
    static int marketDeltaColor(CargoPricePreview preview) {
        int delta = preview == null ? 0 : preview.deltaPercent();
        return delta > 0 ? 0xFF6B6B : delta < 0 ? 0x8ED081 : 0xE7C77A;
    }
    static void appendWrappedLines(Font font, List<String> lines, String text, int width) {
        String remaining = safe(text);
        if (remaining.isBlank()) { lines.add(""); return; }
        while (!remaining.isBlank()) {
            String part = font.plainSubstrByWidth(remaining, width);
            if (part.isBlank()) break;
            lines.add(part);
            remaining = remaining.substring(part.length()).trim();
        }
    }
    static String formatMultiplier(double value) {
        if (Math.rint(value) == value) return String.valueOf((int) value);
        String out = String.format(Locale.ROOT, "%.4f", value);
        while (out.contains(".") && out.endsWith("0")) out = out.substring(0, out.length() - 1);
        return out.endsWith(".") ? out.substring(0, out.length() - 1) : out;
    }
}
