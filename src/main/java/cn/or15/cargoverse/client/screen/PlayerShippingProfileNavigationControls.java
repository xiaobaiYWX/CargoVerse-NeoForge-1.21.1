package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.GuiAtlasRegion;
import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import net.minecraft.client.gui.GuiGraphics;
import cn.or15.cargoverse.client.handbook.HandbookArtwork;

import java.util.List;

/**
 * Draws and hit-tests chapter tabs and sub-page arrows.
 */
final class PlayerShippingProfileNavigationControls {
    private static final List<ChapterTabTextures> CHAPTER_TABS = List.of(
        chapterTab(2), chapterTab(35), chapterTab(68), chapterTab(101), chapterTab(134)
    );
    private static final GuiAtlasRegion PAGE_ARROW = new GuiAtlasRegion(67, 2, 14, 18);
    private static final GuiAtlasRegion TRADE_MAP_TAB = new GuiAtlasRegion(87, 2, 32, 120);

    void render(GuiGraphics graphics, int bookLeft, int bookTop,
                int mouseX, int mouseY, int chapterCount,
                int selectedChapter, boolean showPrevious,
                boolean showNext) {
        for (int chapter = 0;
             chapter < Math.min(chapterCount, CHAPTER_TABS.size()); chapter++) {
            drawChapterTab(graphics, bookLeft, bookTop, mouseX, mouseY,
                chapter, selectedChapter);
        }
        if (chapterCount > PlayerShippingProfileContentCatalog.TRADE_MAP_CHAPTER_INDEX
            && selectedChapter != PlayerShippingProfileContentCatalog.TRADE_MAP_CHAPTER_INDEX) {
            drawTradeMapTab(graphics, bookLeft, bookTop, mouseX, mouseY);
        }
        if (showPrevious) {
            drawPageArrow(graphics, bookLeft, bookTop, mouseX, mouseY, true);
        }
        if (showNext) {
            drawPageArrow(graphics, bookLeft, bookTop, mouseX, mouseY, false);
        }
    }

    int chapterAt(double mouseX, double mouseY, int bookLeft,
                  int bookTop, int chapterCount, int selectedChapter) {
        if (chapterCount > PlayerShippingProfileContentCatalog.TRADE_MAP_CHAPTER_INDEX
            && selectedChapter != PlayerShippingProfileContentCatalog.TRADE_MAP_CHAPTER_INDEX
            && isTradeMapTabAt(mouseX, mouseY, bookLeft, bookTop)) {
            return PlayerShippingProfileContentCatalog.TRADE_MAP_CHAPTER_INDEX;
        }
        for (int chapter = 0;
             chapter < Math.min(chapterCount, CHAPTER_TABS.size()); chapter++) {
            int x = bookLeft + PlayerShippingProfileLayout.CHAPTER_TAB_X;
            int y = bookTop
                + PlayerShippingProfileLayout.chapterTabY(chapter);
            int extension = chapter == selectedChapter
                ? PlayerShippingProfileLayout.CHAPTER_TAB_SELECTED_EXTENSION
                : 0;
            if (isInside(mouseX, mouseY, x - extension, y,
                PlayerShippingProfileLayout.CHAPTER_TAB_WIDTH + extension,
                PlayerShippingProfileLayout.CHAPTER_TAB_HEIGHT)) {
                return chapter;
            }
        }
        return -1;
    }

    private static boolean isTradeMapTabAt(double mouseX, double mouseY,
                                            int bookLeft, int bookTop) {
        return isInside(mouseX, mouseY,
            bookLeft + PlayerShippingProfileLayout.TRADE_MAP_TAB_X,
            bookTop + PlayerShippingProfileLayout.TRADE_MAP_TAB_Y,
            PlayerShippingProfileLayout.TRADE_MAP_TAB_WIDTH,
            PlayerShippingProfileLayout.TRADE_MAP_TAB_HEIGHT);
    }

    private static void drawTradeMapTab(GuiGraphics graphics, int bookLeft,
                                         int bookTop, int mouseX, int mouseY) {
        int x = bookLeft + PlayerShippingProfileLayout.TRADE_MAP_TAB_X;
        int y = bookTop + PlayerShippingProfileLayout.TRADE_MAP_TAB_Y;
        int width = PlayerShippingProfileLayout.TRADE_MAP_TAB_WIDTH;
        int height = PlayerShippingProfileLayout.TRADE_MAP_TAB_HEIGHT;
        TRADE_MAP_TAB.draw(graphics, HandbookArtwork.ATLAS, x, y, width, height);
        GuiButtonFeedback.draw(graphics, x, y, width, height, isTradeMapTabAt(mouseX, mouseY, bookLeft, bookTop));
    }

    boolean isPreviousArrowAt(double mouseX, double mouseY,
                              int bookLeft, int bookTop) {
        return isPageArrowAt(mouseX, mouseY, bookLeft, bookTop,
            PlayerShippingProfileLayout.PREVIOUS_PAGE_ARROW_X);
    }

    boolean isNextArrowAt(double mouseX, double mouseY,
                          int bookLeft, int bookTop) {
        return isPageArrowAt(mouseX, mouseY, bookLeft, bookTop,
            PlayerShippingProfileLayout.NEXT_PAGE_ARROW_X);
    }

    private static void drawChapterTab(GuiGraphics graphics, int bookLeft,
                                       int bookTop, int mouseX, int mouseY,
                                       int chapter, int selectedChapter) {
        int x = bookLeft + PlayerShippingProfileLayout.CHAPTER_TAB_X;
        int y = bookTop
            + PlayerShippingProfileLayout.chapterTabY(chapter);
        int extension = chapter == selectedChapter ? PlayerShippingProfileLayout.CHAPTER_TAB_SELECTED_EXTENSION : 0;
        x -= extension;
        int width = PlayerShippingProfileLayout.CHAPTER_TAB_WIDTH + extension;
        int height = PlayerShippingProfileLayout.CHAPTER_TAB_HEIGHT;
        drawChapterTabParts(graphics, x, y, extension, CHAPTER_TABS.get(chapter));
        GuiButtonFeedback.draw(graphics, x, y, width, height, isInside(mouseX, mouseY, x, y, width, height));
    }

    private static void drawChapterTabParts(GuiGraphics graphics,
                                            int x, int y, int extension,
                                            ChapterTabTextures textures) {
        int centralWidth = PlayerShippingProfileLayout.CHAPTER_TAB_CENTRAL_WIDTH
            + extension;

        textures.start().draw(graphics, HandbookArtwork.ATLAS, x, y);
        int centralX = x + PlayerShippingProfileLayout.CHAPTER_TAB_START_WIDTH;
        textures.central().draw(graphics, HandbookArtwork.ATLAS, centralX, y, centralWidth, textures.central().height());
        textures.end().draw(graphics, HandbookArtwork.ATLAS, centralX + centralWidth, y);
    }

    private static void drawPageArrow(GuiGraphics graphics, int bookLeft,
                                      int bookTop, int mouseX, int mouseY, boolean previous) {
        int localX = previous
            ? PlayerShippingProfileLayout.PREVIOUS_PAGE_ARROW_X
            : PlayerShippingProfileLayout.NEXT_PAGE_ARROW_X;
        int x = bookLeft + localX;
        int y = bookTop + PlayerShippingProfileLayout.PAGE_ARROW_Y;
        if (previous) {
            blitMirroredPageArrow(graphics, x, y);
        } else {
            blitPageArrow(graphics, x, y);
        }
        GuiButtonFeedback.draw(graphics, x, y, PlayerShippingProfileLayout.PAGE_ARROW_WIDTH,
            PlayerShippingProfileLayout.PAGE_ARROW_HEIGHT, isPageArrowAt(mouseX, mouseY, bookLeft, bookTop, localX));
    }

    private static void blitPageArrow(GuiGraphics graphics, int x, int y) {
        PAGE_ARROW.draw(graphics, HandbookArtwork.ATLAS, x, y);
    }

    private static void blitMirroredPageArrow(GuiGraphics graphics, int x, int y) {
        int width = PAGE_ARROW.width();
        int height = PAGE_ARROW.height();
        graphics.blit(HandbookArtwork.ATLAS, x, y, width, height, PAGE_ARROW.u() + width, PAGE_ARROW.v(),
            -width, height, GuiAtlasRegion.SIZE, GuiAtlasRegion.SIZE);
    }

    private static boolean isPageArrowAt(double mouseX, double mouseY,
                                         int bookLeft, int bookTop,
                                         int localX) {
        return isInside(mouseX, mouseY, bookLeft + localX,
            bookTop + PlayerShippingProfileLayout.PAGE_ARROW_Y,
            PlayerShippingProfileLayout.PAGE_ARROW_WIDTH,
            PlayerShippingProfileLayout.PAGE_ARROW_HEIGHT);
    }

    private static boolean isInside(double mouseX, double mouseY,
                                    int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width
            && mouseY >= y && mouseY < y + height;
    }

    private static ChapterTabTextures chapterTab(int v) {
        return new ChapterTabTextures(new GuiAtlasRegion(2, v, 25, 29),
            new GuiAtlasRegion(31, v, 13, 29), new GuiAtlasRegion(48, v, 12, 29));
    }

    private record ChapterTabTextures(GuiAtlasRegion start, GuiAtlasRegion central, GuiAtlasRegion end) {}
}
