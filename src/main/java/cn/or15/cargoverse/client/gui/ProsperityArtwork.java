package cn.or15.cargoverse.client.gui;

import java.util.List;
import net.minecraft.resources.ResourceLocation;

/** The six prosperity stages in the shared prosperity screen atlas. */
public final class ProsperityArtwork {
    public static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath(
        "cargoverse", "textures/gui/world_ui/prosperity_screen/shared.png");
    public static final int ATLAS_SIZE = 256;
    private static final List<Region> LEVELS = List.of(
        new Region(1, 45, 58, 52), new Region(60, 45, 59, 52), new Region(120, 45, 59, 52),
        new Region(180, 45, 58, 52), new Region(1, 98, 58, 52), new Region(60, 98, 58, 52)
    );
    public static final int LEVEL_COUNT = LEVELS.size();

    public static Region level(int level) {
        return LEVELS.get(Math.clamp(level, 0, LEVEL_COUNT - 1));
    }

    public record Region(int u, int v, int width, int height) {}

    private ProsperityArtwork() {}
}
