package cn.or15.cargoverse.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

public final class CargoDescriptionText {
    private CargoDescriptionText() {
    }

    public static List<FormattedCharSequence> split(Font font, String description, int width) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        String normalized = description == null ? "" : description.replace("\r\n", "\n").replace('\r', '\n');
        for (String paragraph : normalized.split("\n", -1)) {
            List<FormattedCharSequence> wrapped = font.split(parseLegacyFormatting(paragraph), Math.max(1, width));
            if (wrapped.isEmpty()) {
                lines.add(FormattedCharSequence.EMPTY);
            } else {
                lines.addAll(wrapped);
            }
        }
        return List.copyOf(lines);
    }

    private static Component parseLegacyFormatting(String text) {
        MutableComponent result = Component.empty();
        Style style = Style.EMPTY;
        int segmentStart = 0;
        for (int i = 0; i + 1 < text.length(); i++) {
            if (text.charAt(i) != '\u00a7') {
                continue;
            }
            ChatFormatting formatting = ChatFormatting.getByCode(text.charAt(i + 1));
            if (formatting == null) {
                continue;
            }
            if (segmentStart < i) {
                result.append(Component.literal(text.substring(segmentStart, i)).setStyle(style));
            }
            style = style.applyLegacyFormat(formatting);
            i++;
            segmentStart = i + 1;
        }
        if (segmentStart < text.length()) {
            result.append(Component.literal(text.substring(segmentStart)).setStyle(style));
        }
        return result;
    }
}
