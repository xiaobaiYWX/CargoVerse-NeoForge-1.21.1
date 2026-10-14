package cn.or15.cargoverse.client.trademap;

import net.minecraft.core.BlockPos;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;

import java.util.Locale;

/** One globally discovered structure plus this client's personal visit time. */
record TradeMapStructureMarker(String instanceId, ResourceLocation structureId,
                               ResourceLocation iconSet, String displayName,
                               BlockPos position, int minX, int minZ,
                               int maxX, int maxZ,
                               TradeMapDiscoveryInfo discovery,
                               long lastVisitedAt) implements TradeMapSelectableMarker {
    public Component mapName() {
        if (this.displayName != null && !this.displayName.isBlank()) {
            return Component.literal(this.displayName);
        }
        if ("minecraft".equals(this.structureId.getNamespace())
            && "cargoverse".equals(this.iconSet.getNamespace())) {
            String key = "screen.cargoverse.trade_map.structure."
                + this.iconSet.getPath();
            if (I18n.exists(key)) return Component.translatable(key);
        }
        return Component.literal(formatPath(this.structureId.getPath()));
    }

    private static String formatPath(String path) {
        String[] words = path.replace('/', ' ').replace('_', ' ')
            .replace('-', ' ').trim().split("\\s+");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            if (!result.isEmpty()) result.append(' ');
            result.append(word.substring(0, 1).toUpperCase(Locale.ROOT));
            if (word.length() > 1) result.append(word.substring(1));
        }
        return result.isEmpty() ? path : result.toString();
    }

    public Kind markerKind() {
        return Kind.STRUCTURE;
    }
}
