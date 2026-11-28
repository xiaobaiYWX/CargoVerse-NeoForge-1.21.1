package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.client.gui.GuiAtlasRegion;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Fixed artwork for vanilla structures and map overlays. */
public enum TradeMapMarkerIcon {
    VILLAGE(66, 162, 35, 24, "village_plains", "village_desert", "village_savanna", "village_snowy", "village_taiga"),
    PILLAGER_OUTPOST(226, 2, 20, 27, "pillager_outpost"),
    MINESHAFT(142, 166, 29, 24, "mineshaft", "mineshaft_mesa"),
    WOODLAND_MANSION(156, 84, 37, 26, "mansion"),
    JUNGLE_TEMPLE(102, 48, 36, 27, "jungle_pyramid"),
    DESERT_TEMPLE(156, 140, 37, 24, "desert_pyramid"),
    IGLOO(226, 32, 28, 20, "igloo"),
    SHIPWRECK(66, 134, 35, 25, "shipwreck", "shipwreck_beached"),
    SWAMP_HUT(156, 112, 30, 26, "swamp_hut"),
    STRONGHOLD(174, 166, 33, 23, "stronghold"),
    OCEAN_MONUMENT(218, 56, 35, 26, "monument"),
    OCEAN_RUINS(210, 166, 36, 22, "ocean_ruin_cold", "ocean_ruin_warm"),
    NETHER_FORTRESS(188, 112, 37, 25, "fortress"),
    END_CITY(144, 42, 32, 29, "end_city"),
    BASTION_REMNANT(104, 146, 35, 24, "bastion_remnant"),
    RUINED_PORTAL(196, 84, 34, 26,
        "ruined_portal", "ruined_portal_desert", "ruined_portal_jungle", "ruined_portal_swamp",
        "ruined_portal_mountain", "ruined_portal_ocean", "ruined_portal_nether"),
    ANCIENT_CITY(178, 56, 38, 26, "ancient_city"),
    TRAIL_RUINS(196, 140, 36, 24, "trail_ruins"),
    TRIAL_CHAMBERS(228, 112, 26, 24, "trial_chambers"),
    UNKNOWN_STRUCTURE(70, 48, 30, 29),
    PLAYER(198, 2, 26, 52);

    private static final Map<ResourceLocation, TradeMapMarkerIcon> BY_STRUCTURE = new HashMap<>();

    static {
        for (TradeMapMarkerIcon icon : values()) {
            for (String path : icon.structurePaths) {
                BY_STRUCTURE.put(ResourceLocation.withDefaultNamespace(path), icon);
            }
        }
    }

    private final String path;
    private final GuiAtlasRegion region;
    private final String[] structurePaths;

    TradeMapMarkerIcon(int u, int v, int width, int height, String... structurePaths) {
        this.path = name().toLowerCase(Locale.ROOT);
        this.region = new GuiAtlasRegion(u, v, width, height);
        this.structurePaths = structurePaths;
    }

    static TradeMapMarkerIcon forStructure(ResourceLocation id) {
        return BY_STRUCTURE.getOrDefault(id, UNKNOWN_STRUCTURE);
    }

    String translationKey() {
        return "screen.cargoverse.trade_map.structure." + path;
    }

    GuiAtlasRegion region() { return region; }
    int width() { return region.width(); }
    int height() { return region.height(); }
}
