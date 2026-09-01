package cn.or15.cargoverse.client.gui.instrument;

import net.minecraft.resources.ResourceLocation;

/** Resolves textures owned by the reusable instrument library. */
final class InstrumentTextures {
    private static final String ROOT = "textures/gui/instruments/";

    private InstrumentTextures() {
    }

    static ResourceLocation resolve(String instrument, String name) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse",
            ROOT + instrument + "/" + name + ".png");
    }
}
