package cn.or15.cargoverse.client.gui.terminal;

import net.minecraft.network.chat.Component;

/** Code-point-safe fitting shared by terminal split-flap labels. */
final class TerminalDisplayText {
    private TerminalDisplayText() {
    }

    static String fitWithSuffix(String label, String suffix, int slots) {
        String safeLabel = label == null ? "" : label.trim();
        String safeSuffix = suffix == null ? "" : suffix;
        int suffixLength = codePointLength(safeSuffix);
        if (suffixLength >= slots) return firstCodePoints(safeSuffix, slots);
        int labelSlots = slots - suffixLength;
        if (codePointLength(safeLabel) > labelSlots) {
            safeLabel = labelSlots <= 1 ? firstCodePoints(safeLabel, labelSlots)
                : firstCodePoints(safeLabel, labelSlots - 1) + "…";
        }
        return safeLabel + safeSuffix;
    }

    static String unbound() {
        return Component.translatable(
            "display.cargoverse.trade_point.unbound").getString();
    }

    static String noContainer() {
        return Component.translatable(
            "display.cargoverse.terminal.no_container").getString();
    }

    private static int codePointLength(String value) {
        return value.codePointCount(0, value.length());
    }

    private static String firstCodePoints(String value, int count) {
        if (count <= 0) return "";
        int end = value.offsetByCodePoints(0,
            Math.min(count, codePointLength(value)));
        return value.substring(0, end);
    }
}
