package cn.or15.cargoverse.client.trademap;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;

import java.util.Locale;

/** One globally discovered structure plus this client's personal visit time. */
record TradeMapStructureMarker(String instanceId, ResourceLocation structureId,
                               BlockPos position, int minX, int minZ,
                               int maxX, int maxZ,
                               TradeMapDiscoveryInfo discovery,
                               long lastVisitedAt) implements TradeMapSelectableMarker {
    TradeMapMarkerIcon icon() {
        return TradeMapMarkerIcon.forStructure(this.structureId);
    }

    public Component mapName() {
        TradeMapMarkerIcon icon = icon();
        String fallback = formatPath(this.structureId.getPath());
        if (icon == TradeMapMarkerIcon.UNKNOWN_STRUCTURE) return Component.literal(fallback);
        return Component.translatableWithFallback(icon.translationKey(), fallback);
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
