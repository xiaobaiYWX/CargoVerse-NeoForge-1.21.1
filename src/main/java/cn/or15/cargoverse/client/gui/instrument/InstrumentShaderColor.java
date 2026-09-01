package cn.or15.cargoverse.client.gui.instrument;

import com.mojang.blaze3d.systems.RenderSystem;

/** Applies and resets the GUI texture tint shared by instrument renderers. */
final class InstrumentShaderColor {
    private InstrumentShaderColor() {
    }

    static void apply(int argb) {
        RenderSystem.setShaderColor((argb >>> 16 & 0xFF) / 255.0F,
            (argb >>> 8 & 0xFF) / 255.0F,
            (argb & 0xFF) / 255.0F,
            (argb >>> 24 & 0xFF) / 255.0F);
    }

    static void reset() {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
