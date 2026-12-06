package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.client.worldui.WorldUiTextCache;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;
import java.util.Objects;

/** Draws split-flap animation frames inside instrument-specific slot artwork. */
final class SplitFlapFrameRenderer {
    private SplitFlapFrameRenderer() {
    }

    static void renderGui(GuiGraphics graphics, Font font,
                          List<SplitFlapDisplay.SlotFrame> frames,
                          int textColor, GlyphPlacement placement) {
        Objects.requireNonNull(graphics, "graphics");
        Objects.requireNonNull(font, "font");
        Objects.requireNonNull(frames, "frames");
        Objects.requireNonNull(placement, "placement");
        for (int index = 0; index < frames.size(); index++) {
            SplitFlapDisplay.SlotFrame frame = frames.get(index);
            if (!frame.isVisible()) continue;
            var text = WorldUiTextCache.prepare(font, frame.character());
            Glyph glyph = placement.place(index, text.width(),
                font.lineHeight, frame.verticalFactor());
            graphics.pose().pushPose();
            graphics.pose().translate(glyph.x(), glyph.y(), 10.0D);
            graphics.pose().scale((float) glyph.horizontalScale(),
                (float) glyph.verticalScale(), 1.0F);
            graphics.drawString(font, text.sequence(), 0, 0, textColor, false);
            graphics.pose().popPose();
        }
    }

    static void renderWorld(WorldUiRenderContext context,
                            List<SplitFlapDisplay.SlotFrame> frames,
                            int textColor, double outward,
                            GlyphPlacement placement) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(frames, "frames");
        Objects.requireNonNull(placement, "placement");
        for (int index = 0; index < frames.size(); index++) {
            SplitFlapDisplay.SlotFrame frame = frames.get(index);
            if (!frame.isVisible()) continue;
            var text = context.literalText(frame.character());
            Glyph glyph = placement.place(index, text.width(),
                context.textHeight(1.0D), frame.verticalFactor());
            context.drawText(text, glyph.x(), glyph.y(), glyph.horizontalScale(),
                glyph.verticalScale(), outward, textColor);
        }
    }

    @FunctionalInterface
    interface GlyphPlacement {
        Glyph place(int index, double unscaledWidth,
                    double lineHeight, double verticalFactor);
    }

    record Glyph(double x, double y, double horizontalScale,
                 double verticalScale) {
    }
}
