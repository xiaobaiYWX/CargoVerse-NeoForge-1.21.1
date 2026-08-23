package cn.or15.cargoverse.trademap.marker;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;

/** Stable icon-set catalogue shared by data-pack rules and the client overlay renderer. */
public final class TradeMapMarkerIconSets {
    private static final Map<ResourceLocation, IconSet> ICONS = new LinkedHashMap<>();

    public static final ResourceLocation UNKNOWN = id("unknown_structure");
    public static final ResourceLocation PLAYER = id("player");

    static {
        register("village", 35, 24);
        register("pillager_outpost", 20, 27);
        register("mineshaft", 29, 24);
        register("woodland_mansion", 37, 26);
        register("jungle_temple", 36, 27);
        register("desert_temple", 37, 24);
        register("igloo", 28, 20);
        register("shipwreck", 35, 25);
        register("swamp_hut", 30, 26);
        register("stronghold", 33, 23);
        register("ocean_monument", 35, 26);
        register("ocean_ruins", 36, 22);
        register("nether_fortress", 37, 25);
        register("end_city", 32, 29);
        register("bastion_remnant", 35, 24);
        register("ruined_portal", 34, 26);
        register("ancient_city", 38, 26);
        register("trail_ruins", 36, 24);
        register("trial_chambers", 26, 24);

        register("castle", 33, 36);
        register("town", 35, 31);
        register("portal_entrance", 30, 34);
        register("ship", 35, 38);
        register("lighthouse", 32, 38);
        register("dungeon", 34, 30);
        register("aircraft", 33, 31);
        register("ruins", 37, 31);
        register("factory", 30, 36);
        register("research_facility", 35, 31);
        register("watchtower", 19, 38);
        register("maze", 31, 30);
        register("farmstead", 37, 32);
        register("temple", 33, 32);
        register("market", 38, 31);

        register("unknown_structure", 30, 29);
        register("player", 26, 44);
    }

    public static boolean contains(ResourceLocation id) {
        return id != null && ICONS.containsKey(id);
    }

    public static boolean isStructureIconSet(ResourceLocation id) {
        return contains(id) && !PLAYER.equals(id);
    }

    public static IconSet get(ResourceLocation id) {
        return ICONS.getOrDefault(id, ICONS.get(UNKNOWN));
    }

    public static Map<ResourceLocation, IconSet> all() {
        return Map.copyOf(ICONS);
    }

    private static void register(String path, int width, int height) {
        ResourceLocation id = id(path);
        ICONS.put(id, new IconSet(id, ResourceLocation.fromNamespaceAndPath(
            CargoVerseMod.MOD_ID, "textures/gui/trade_map/markers/" + path + ".png"),
            width, height));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }

    public record IconSet(ResourceLocation id, ResourceLocation texture,
                          int width, int height) {
    }

    private TradeMapMarkerIconSets() {
    }
}
