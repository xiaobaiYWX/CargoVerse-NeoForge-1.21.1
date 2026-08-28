package cn.or15.cargoverse.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

final class CargoAffixIconRenderer {
    private static final int ICON_SIZE = 12;
    private static final int ICON_STEP = 14;
    private static final Map<String, IconTexture> ICONS = Map.ofEntries(
        icon("time_limit", 16, 21),
        icon("moisture_proof", 32, 32),
        icon("cold_proof", 32, 32),
        icon("keep_upright", 21, 22),
        icon("fragile", 18, 25),
        icon("cold_chain", 30, 27),
        icon("height_limit", 27, 26),
        icon("light_sensitive", 24, 26),
        icon("radioactive", 32, 32),
        icon("flammable", 30, 30)
    );

    private CargoAffixIconRenderer() {
    }

    static Component render(GuiGraphics graphics, Font font, String label, String noneText,
                            List<String> affixIds, List<String> affixNameKeys,
                            int x, int y, int mouseX, int mouseY, int color) {
        CargoCompactText.draw(graphics, font, label, x, y + 2, color, false);
        int iconX = label == null || label.isBlank()
            ? x
            : x + CargoCompactText.width(font, label) + 3;
        if (affixIds == null || affixIds.isEmpty()) {
            CargoCompactText.draw(graphics, font, noneText, iconX, y + 2, color, false);
            return null;
        }

        Component hovered = null;
        for (int i = 0; i < affixIds.size(); i++) {
            String id = path(affixIds.get(i));
            IconTexture icon = ICONS.get(id);
            if (icon == null) continue;
            int drawX = iconX + i * ICON_STEP;
            int drawW = ICON_SIZE;
            int drawH = Math.max(1, Math.round(ICON_SIZE * icon.height / (float) icon.width));
            if (drawH > ICON_SIZE) {
                drawW = Math.max(1, Math.round(ICON_SIZE * icon.width / (float) icon.height));
                drawH = ICON_SIZE;
            }
            int actualX = drawX + (ICON_SIZE - drawW) / 2;
            int actualY = y + (ICON_SIZE - drawH) / 2;
            graphics.blit(icon.texture, actualX, actualY, drawW, drawH, 0.0F, 0.0F,
                icon.width, icon.height, icon.width, icon.height);
            if (mouseX >= drawX && mouseX < drawX + ICON_SIZE && mouseY >= y && mouseY < y + ICON_SIZE) {
                String nameKey = affixNameKeys != null && i < affixNameKeys.size() ? affixNameKeys.get(i) : "";
                hovered = nameKey.startsWith("affix.") ? Component.translatable(nameKey) : Component.literal(nameKey.isBlank() ? affixIds.get(i) : nameKey);
            }
        }
        return hovered;
    }

    private static Map.Entry<String, IconTexture> icon(String id, int width, int height) {
        return Map.entry(id, new IconTexture(
            ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/block/decal/warning_" + id + ".png"),
            width,
            height
        ));
    }

    private static String path(String id) {
        if (id == null) return "";
        int separator = id.indexOf(':');
        return separator >= 0 ? id.substring(separator + 1) : id;
    }

    private record IconTexture(ResourceLocation texture, int width, int height) {
    }
}
