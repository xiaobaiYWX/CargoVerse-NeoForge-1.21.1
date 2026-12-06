package cn.or15.cargoverse.client.handbook;

import net.minecraft.resources.ResourceLocation;

/** Player-facing encyclopedia sections, independent of server profile data. */
public enum HandbookCategory {
    GETTING_STARTED("getting_started", 38),
    TRADING("trading", 39),
    CONTAINERS("containers", 39),
    PLAYER_TRADE_POINTS("player_trade_points", 39),
    MAP_AND_NAVIGATION("map_and_navigation", 39),
    VEHICLE_INSTRUMENTS("vehicle_instruments", 39);

    public static final String LANGUAGE_PREFIX =
        "screen.cargoverse.player_shipping_profile.encyclopedia.";
    private final String id;
    private final int iconHeight;
    private final ResourceLocation icon;

    HandbookCategory(String id, int iconHeight) {
        this.id = id;
        this.iconHeight = iconHeight;
        icon = ResourceLocation.fromNamespaceAndPath("cargoverse",
            "textures/gui/player_shipping_profile/encyclopedia/" + id + ".png");
    }

    public String id() { return id; }
    public int iconHeight() { return iconHeight; }
    public ResourceLocation icon() { return icon; }
    public String titleKey() { return LANGUAGE_PREFIX + id + ".title"; }
    public String summaryKey() { return LANGUAGE_PREFIX + id + ".summary"; }

    public static HandbookCategory byId(String id) {
        for (HandbookCategory category : values()) {
            if (category.id.equals(id)) return category;
        }
        return null;
    }
}
