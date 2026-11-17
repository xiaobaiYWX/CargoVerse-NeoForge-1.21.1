package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaType;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.resources.ResourceLocation;

/** Shared model manifest for baking and rendering every area-marker variant. */
public final class PlayerTradeAreaMarkerModels {
    private static final List<String> PARTS = List.of(
        "rotor_core", "arm_0", "arm_1", "arm_2", "arm_3");

    private PlayerTradeAreaMarkerModels() {
    }

    /** Rotor first, followed by the four arms in their authored order. */
    public static List<ResourceLocation> parts(PlayerTradeAreaType type) {
        if (type == PlayerTradeAreaType.LOADING || type == PlayerTradeAreaType.UNLOADING) return List.of();
        String root = "block/player_trade_area_marker/"
            + type.name().toLowerCase(Locale.ROOT) + "/";
        return PARTS.stream().map(part -> ResourceLocation.fromNamespaceAndPath(
            CargoVerseMod.MOD_ID, root + part)).toList();
    }

    public static List<ResourceLocation> modelLocations() {
        return Arrays.stream(PlayerTradeAreaType.values())
            .flatMap(type -> parts(type).stream()).toList();
    }
}
