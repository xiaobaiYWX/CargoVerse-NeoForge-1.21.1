package cn.or15.cargoverse.client.gui;

import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.Optional;

/** Shared cargo-affix icon source for screens and world-facing icon monitors. */
public final class CargoAffixIcon {
    private static final Map<String, Size> SIZES = Map.ofEntries(
        Map.entry("time_limit", new Size(16, 21)),
        Map.entry("moisture_proof", new Size(32, 32)),
        Map.entry("cold_proof", new Size(32, 32)),
        Map.entry("keep_upright", new Size(21, 22)),
        Map.entry("fragile", new Size(18, 25)),
        Map.entry("cold_chain", new Size(30, 27)),
        Map.entry("height_limit", new Size(27, 26)),
        Map.entry("light_sensitive", new Size(24, 26)),
        Map.entry("radioactive", new Size(32, 32)),
        Map.entry("flammable", new Size(30, 30))
    );

    public static Optional<IconMonitor.Icon> monitorIcon(String affixId) {
        String path = path(affixId);
        Size size = SIZES.get(path);
        if (size == null) return Optional.empty();
        return Optional.of(new IconMonitor.Icon(texture(path),
            size.width(), size.height()));
    }

    public static ResourceLocation texture(String affixId) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse",
            "textures/block/decal/warning_" + path(affixId) + ".png");
    }

    private static String path(String id) {
        if (id == null) return "";
        int separator = id.indexOf(':');
        return separator >= 0 ? id.substring(separator + 1) : id;
    }

    private record Size(int width, int height) {
    }

    private CargoAffixIcon() {
    }
}
