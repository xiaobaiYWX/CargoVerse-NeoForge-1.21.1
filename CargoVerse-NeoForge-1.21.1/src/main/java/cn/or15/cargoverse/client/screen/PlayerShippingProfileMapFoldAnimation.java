package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Owns the folded map, its two unfolding stages and the reverse folding sequence. */
final class PlayerShippingProfileMapFoldAnimation {
    private static final long FRAME_MILLIS = 35L;
    private static final ResourceLocation FOLDED = texture("folded");
    private static final ResourceLocation BORDER = texture("border");
    private static final int FOLDED_WIDTH = 171;
    private static final int FOLDED_HEIGHT = 120;
    private static final int VERTICAL_STAGE_ANCHOR_WIDTH = 338;
    private static final Frame[] FRAMES = {
        frame("stage_1/1", 171, 127),
        frame("stage_1/2", 171, 138),
        frame("stage_1/3", 171, 143),
        frame("stage_1/4", 196, 143),
        frame("stage_1/5", 245, 138),
        frame("stage_1/6", 297, 127),
        frame("stage_1/7", 338, 114),
        verticalFrame("stage_2/0", 348, 114),
        verticalFrame("stage_2/1", 352, 115),
        verticalFrame("stage_2/2", 356, 115),
        verticalFrame("stage_2/3", 356, 132),
        verticalFrame("stage_2/4", 352, 164),
        verticalFrame("stage_2/5", 348, 196),
        verticalFrame("stage_2/6", 340, 229)
    };

    private State state = State.FOLDED;
    private long startedAtMillis;

    void unfold(long nowMillis) {
        if (state != State.FOLDED) return;
        state = State.UNFOLDING;
        startedAtMillis = nowMillis;
    }

    void fold(long nowMillis) {
        if (state == State.UNFOLDING) {
            int index = (int) Math.min(FRAMES.length - 1,
                Math.max(0L, nowMillis - startedAtMillis) / FRAME_MILLIS);
            state = State.FOLDING;
            startedAtMillis = nowMillis
                - (FRAMES.length - 1 - index) * FRAME_MILLIS;
            return;
        }
        if (state != State.EXPANDED) return;
        state = State.FOLDING;
        startedAtMillis = nowMillis;
    }

    void update(long nowMillis) {
        if (!isAnimating()
            || nowMillis - startedAtMillis < FRAME_MILLIS * FRAMES.length) return;
        state = state == State.UNFOLDING ? State.EXPANDED : State.FOLDED;
    }

    boolean isAnimating() {
        return state == State.UNFOLDING || state == State.FOLDING;
    }

    boolean isFolded() {
        return state == State.FOLDED;
    }

    boolean isExpanded() {
        return state == State.EXPANDED;
    }

    void renderBorder(GuiGraphics graphics, int bookLeft, int bookTop) {
        Frame expanded = FRAMES[FRAMES.length - 1];
        graphics.blit(BORDER, expandedLeft(bookLeft), expandedTop(bookTop),
            expanded.width(), expanded.height(), 0.0F, 0.0F,
            expanded.width(), expanded.height(), expanded.width(), expanded.height());
    }

    static int expandedLeft(int bookLeft) {
        return rightEdge(bookLeft) - VERTICAL_STAGE_ANCHOR_WIDTH;
    }

    static int expandedTop(int bookTop) {
        return bookTop + PlayerShippingProfileLayout.TRADE_MAP_TAB_Y;
    }

    static int expandedWidth() {
        return FRAMES[FRAMES.length - 1].width();
    }

    static int expandedHeight() {
        return FRAMES[FRAMES.length - 1].height();
    }

    boolean isMapAt(double mouseX, double mouseY, int bookLeft, int bookTop) {
        int width = isExpanded() ? FRAMES[FRAMES.length - 1].width() : FOLDED_WIDTH;
        int height = isExpanded() ? FRAMES[FRAMES.length - 1].height() : FOLDED_HEIGHT;
        int anchorWidth = isExpanded() ? VERTICAL_STAGE_ANCHOR_WIDTH : FOLDED_WIDTH;
        int x = rightEdge(bookLeft) - anchorWidth;
        int y = bookTop + PlayerShippingProfileLayout.TRADE_MAP_TAB_Y;
        return mouseX >= x && mouseX < x + width
            && mouseY >= y && mouseY < y + height;
    }

    void render(GuiGraphics graphics, int bookLeft, int bookTop,
                int mouseX, int mouseY, long nowMillis) {
        Frame frame;
        if (isFolded()) {
            frame = new Frame(FOLDED, FOLDED_WIDTH, FOLDED_HEIGHT, FOLDED_WIDTH);
        } else if (isExpanded()) {
            frame = FRAMES[FRAMES.length - 1];
        } else {
            int index = (int) Math.min(FRAMES.length - 1,
                Math.max(0L, nowMillis - startedAtMillis) / FRAME_MILLIS);
            frame = FRAMES[state == State.UNFOLDING
                ? index : FRAMES.length - 1 - index];
        }
        // Stage one unfolds leftwards from the chapter tab. Stage two keeps
        // the paper's left edge fixed; its varying canvas width comes from
        // the moving bottom flap, not horizontal movement of the top sheet.
        graphics.blit(frame.texture(), rightEdge(bookLeft) - frame.anchorWidth(),
            bookTop + PlayerShippingProfileLayout.TRADE_MAP_TAB_Y,
            frame.width(), frame.height(), 0.0F, 0.0F,
            frame.width(), frame.height(), frame.width(), frame.height());
        if (isFolded()) GuiButtonFeedback.draw(graphics, rightEdge(bookLeft) - FOLDED_WIDTH,
            bookTop + PlayerShippingProfileLayout.TRADE_MAP_TAB_Y, FOLDED_WIDTH, FOLDED_HEIGHT,
            isMapAt(mouseX, mouseY, bookLeft, bookTop));
    }

    private static int rightEdge(int bookLeft) {
        return bookLeft + PlayerShippingProfileLayout.TRADE_MAP_TAB_X
            + PlayerShippingProfileLayout.TRADE_MAP_TAB_WIDTH;
    }

    private static Frame frame(String path, int width, int height) {
        return new Frame(texture(path), width, height, width);
    }

    private static Frame verticalFrame(String path, int width, int height) {
        return new Frame(texture(path), width, height, VERTICAL_STAGE_ANCHOR_WIDTH);
    }

    private static ResourceLocation texture(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "textures/gui/player_shipping_profile/map_fold/" + path + ".png");
    }

    private enum State { FOLDED, UNFOLDING, EXPANDED, FOLDING }

    private record Frame(ResourceLocation texture, int width, int height,
                         int anchorWidth) {
    }
}
