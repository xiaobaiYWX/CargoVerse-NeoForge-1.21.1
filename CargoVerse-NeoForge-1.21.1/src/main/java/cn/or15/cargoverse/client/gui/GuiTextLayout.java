package cn.or15.cargoverse.client.gui;

import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;

/** Fits localized text into a fixed GUI area using the active font metrics. */
public record GuiTextLayout(float scale, List<FormattedText> lines, boolean truncated) {
    private static final FormattedText ELLIPSIS = FormattedText.of("…");
    private static final int SCALE_SEARCH_STEPS = 7;

    public enum Alignment { TOP_LEFT, CENTER_LEFT, CENTER }

    public GuiTextLayout {
        lines = List.copyOf(lines);
    }

    public static GuiTextLayout drawFitted(GuiGraphics graphics, Font font, FormattedText text,
                                           float x, float y, int width, int height,
                                           float preferredScale, float minimumScale, Alignment alignment, int color) {
        var layout = fit(font.getSplitter(), font.lineHeight, text, width, height, preferredScale, minimumScale);
        layout.draw(graphics, font, x, y, width, height, alignment, color);
        return layout;
    }

    public void draw(GuiGraphics graphics, Font font, float x, float y, int width, int height, Alignment alignment, int color) {
        if (lines.isEmpty()) return;
        var pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(x, y + (alignment == Alignment.TOP_LEFT ? 0 : centeredY(font.lineHeight, height)), 0.0F);
            pose.scale(scale, scale, 1.0F);
            float sourceWidth = width / scale;
            int lineY = 0;
            for (var line : lines) {
                var visual = Language.getInstance().getVisualOrder(line);
                float lineX = alignment == Alignment.CENTER
                    ? Math.max(0, (sourceWidth - font.getSplitter().stringWidth(visual)) / 2.0F)
                    : 0.0F;
                graphics.drawString(font, visual, lineX, lineY, color, false);
                lineY += font.lineHeight + 1;
            }
        } finally {
            pose.popPose();
        }
    }

    public int width(StringSplitter splitter) {
        float longest = 0;
        for (var line : lines) longest = Math.max(longest, splitter.stringWidth(line));
        return (int) Math.ceil(longest * scale);
    }

    public int height(int lineHeight) {
        return (int) Math.ceil(textHeight(lineHeight));
    }

    float centeredY(int lineHeight, int areaHeight) {
        return Math.max(0, (areaHeight - textHeight(lineHeight)) / 2.0F);
    }

    public float textHeight(int lineHeight) {
        return lines.isEmpty() ? 0 : lineHeight * scale + (lines.size() - 1) * lineAdvance(lineHeight);
    }

    public float lineAdvance(int lineHeight) {
        return (lineHeight + 1) * scale;
    }

    public static GuiTextLayout fit(StringSplitter splitter, int lineHeight, FormattedText text,
                                    int width, int height, float preferredScale, float minimumScale) {
        return fit(splitter, lineHeight, text, width, height, preferredScale, minimumScale, false);
    }

    public static GuiTextLayout fitWrapped(StringSplitter splitter, int lineHeight, FormattedText text,
                                           int width, int height, float preferredScale, float minimumScale) {
        return fit(splitter, lineHeight, text, width, height, preferredScale, minimumScale, true);
    }

    private static GuiTextLayout fit(StringSplitter splitter, int lineHeight, FormattedText text,
                                     int width, int height, float preferredScale, float minimumScale,
                                     boolean preferWrapping) {
        float largestScale = Math.min(preferredScale, height / (float) lineHeight);
        if (largestScale < minimumScale || width <= 0) {
            return new GuiTextLayout(minimumScale, List.of(), true);
        }

        if (!preferWrapping && text.getString().indexOf('\n') < 0) {
            float textWidth = splitter.stringWidth(text);
            float singleScale = textWidth == 0 ? largestScale : Math.min(largestScale, width / textWidth);
            if (singleScale >= minimumScale) {
                return new GuiTextLayout(singleScale, List.of(text), false);
            }
        }

        GuiTextLayout largest = wrap(splitter, text, width, largestScale);
        if (largest.fits(splitter, lineHeight, width, height)) return largest;
        GuiTextLayout best = wrap(splitter, text, width, minimumScale);
        if (!best.fits(splitter, lineHeight, width, height)) {
            return best.truncate(splitter, lineHeight, width, height);
        }
        for (int attempt = 0; attempt < SCALE_SEARCH_STEPS; attempt++) {
            float candidateScale = (best.scale() + largestScale) / 2.0F;
            GuiTextLayout candidate = wrap(splitter, text, width, candidateScale);
            if (candidate.fits(splitter, lineHeight, width, height)) {
                best = candidate;
            } else {
                largestScale = candidateScale;
            }
        }
        return best;
    }

    private static GuiTextLayout wrap(StringSplitter splitter, FormattedText text, int width, float scale) {
        return new GuiTextLayout(scale, splitter.splitLines(text, sourceWidth(width, scale), Style.EMPTY), false);
    }

    private boolean fits(StringSplitter splitter, int lineHeight, int width, int height) {
        return lines.size() <= lineCapacity(lineHeight, height)
            && lines.stream().allMatch(line -> splitter.stringWidth(line) <= sourceWidth(width, scale));
    }

    private GuiTextLayout truncate(StringSplitter splitter, int lineHeight, int width, int height) {
        int count = Math.min(lines.size(), lineCapacity(lineHeight, height));
        int budget = sourceWidth(width, scale);
        int ellipsisWidth = (int) Math.ceil(splitter.stringWidth(ELLIPSIS));
        var visible = new ArrayList<FormattedText>(count);
        for (int index = 0; index < count; index++) {
            FormattedText line = lines.get(index);
            boolean overflow = index == count - 1 && count < lines.size()
                || splitter.stringWidth(line) * scale > width;
            if (overflow) {
                line = ellipsisWidth <= budget
                    ? FormattedText.composite(splitter.headByWidth(line, budget - ellipsisWidth, Style.EMPTY), ELLIPSIS)
                    : FormattedText.EMPTY;
            }
            visible.add(line);
        }
        return new GuiTextLayout(scale, visible, true);
    }

    private int lineCapacity(int lineHeight, int height) {
        return 1 + (int) Math.floor((height / scale - lineHeight) / (lineHeight + 1));
    }

    private static int sourceWidth(int width, float scale) {
        return (int) Math.floor(width / scale);
    }
}
