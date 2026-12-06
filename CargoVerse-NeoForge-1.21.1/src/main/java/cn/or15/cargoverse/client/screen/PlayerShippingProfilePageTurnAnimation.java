package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Owns the visual and pending navigation state of a single page turn.
 */
final class PlayerShippingProfilePageTurnAnimation {
    private static final long BLANK_HOLD_MILLIS = 40L;
    private static final long FRAME_MILLIS = 50L;
    private static final ResourceLocation BLANK_PAGE = texture("blank_page");
    private static final PageTurnFrame[] FRAMES = {
        new PageTurnFrame(texture("frame_1"), 134, 236, true),
        new PageTurnFrame(texture("frame_2"), 105, 252, true),
        new PageTurnFrame(texture("frame_3"), 52, 256, true),
        new PageTurnFrame(texture("frame_4"), 52, 256, false),
        new PageTurnFrame(texture("frame_5"), 105, 252, false),
        new PageTurnFrame(texture("frame_6"), 134, 236, false)
    };
    private static final long TOTAL_MILLIS =
        BLANK_HOLD_MILLIS + FRAME_MILLIS * FRAMES.length;

    private boolean active;
    private boolean forward;
    private long startedAtMillis;
    private int targetChapter;
    private int targetSubPage;

    public boolean isActive() {
        return active;
    }

    public void start(int chapter, int subPage, boolean turnForward,
                      long nowMillis) {
        targetChapter = chapter;
        targetSubPage = subPage;
        forward = turnForward;
        startedAtMillis = nowMillis;
        active = true;
    }

    public boolean isComplete(long nowMillis) {
        return active && nowMillis - startedAtMillis >= TOTAL_MILLIS;
    }

    public int targetChapter() {
        return targetChapter;
    }

    public int targetSubPage() {
        return targetSubPage;
    }

    public void finish() {
        active = false;
    }

    public void render(GuiGraphics graphics, int bookLeft, int bookTop,
                       long nowMillis) {
        if (!active) {
            return;
        }
        drawBlankPage(graphics, bookLeft, bookTop);

        long animationMillis = nowMillis - startedAtMillis
            - BLANK_HOLD_MILLIS;
        if (animationMillis < 0L) {
            return;
        }
        int sequenceIndex = (int) (animationMillis / FRAME_MILLIS);
        if (sequenceIndex >= FRAMES.length) {
            return;
        }
        int sourceIndex = forward
            ? sequenceIndex
            : FRAMES.length - 1 - sequenceIndex;
        drawFrame(graphics, bookLeft, bookTop, FRAMES[sourceIndex]);
    }

    private static void drawBlankPage(GuiGraphics graphics, int bookLeft,
                                      int bookTop) {
        graphics.blit(BLANK_PAGE,
            bookLeft + PlayerShippingProfileLayout.PAGE_BACKGROUND_X,
            bookTop + PlayerShippingProfileLayout.PAGE_BACKGROUND_Y,
            PlayerShippingProfileLayout.PAGE_BACKGROUND_WIDTH,
            PlayerShippingProfileLayout.PAGE_BACKGROUND_HEIGHT,
            0.0F, 0.0F,
            PlayerShippingProfileLayout.PAGE_BACKGROUND_WIDTH,
            PlayerShippingProfileLayout.PAGE_BACKGROUND_HEIGHT,
            PlayerShippingProfileLayout.PAGE_BACKGROUND_WIDTH,
            PlayerShippingProfileLayout.PAGE_BACKGROUND_HEIGHT);
    }

    private static void drawFrame(GuiGraphics graphics, int bookLeft,
                                  int bookTop, PageTurnFrame frame) {
        int localX = frame.extendsRight()
            ? PlayerShippingProfileLayout.PAGE_TURN_SPINE_X
            : PlayerShippingProfileLayout.PAGE_TURN_SPINE_X
                - frame.width() + 1;
        int localY = PlayerShippingProfileLayout.BOOK_HEIGHT
            - frame.height() + PlayerShippingProfileLayout.PAGE_TURN_OFFSET_Y;
        graphics.blit(frame.texture(), bookLeft + localX, bookTop + localY,
            frame.width(), frame.height(), 0.0F, 0.0F,
            frame.width(), frame.height(), frame.width(), frame.height());
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "textures/gui/player_shipping_profile/page_turn/" + name
                + ".png");
    }

    private record PageTurnFrame(ResourceLocation texture, int width,
                                 int height, boolean extendsRight) {
    }
}
