package cn.or15.cargoverse.client.gui;

import java.util.List;
import net.minecraft.resources.ResourceLocation;

/** The six prosperity stages shared by world displays, the map and the handbook. */
public final class ProsperityArtwork {
    public static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath(
        "cargoverse", "textures/gui/shared/prosperity_levels.png");
    public static final int ATLAS_SIZE = 256;
    private static final List<Region> LEVELS = List.of(
        new Region(2, 2, 58, 52), new Region(64, 2, 59, 52), new Region(127, 2, 59, 52),
        new Region(190, 2, 58, 52), new Region(2, 58, 58, 52), new Region(64, 58, 58, 52)
    );
    public static final int LEVEL_COUNT = LEVELS.size();

    public static Region level(int level) {
        return LEVELS.get(Math.clamp(level, 0, LEVEL_COUNT - 1));
    }

    public record Region(int u, int v, int width, int height) {}

    private ProsperityArtwork() {}
}
