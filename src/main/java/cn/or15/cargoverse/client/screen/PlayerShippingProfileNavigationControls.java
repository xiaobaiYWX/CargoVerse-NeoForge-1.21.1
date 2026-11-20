package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Draws and hit-tests chapter tabs and sub-page arrows.
 */
final class PlayerShippingProfileNavigationControls {
    private static final List<ChapterTabTextures> CHAPTER_TABS = List.of(
        chapterTab("tag1"),
        chapterTab("tag2"),
        chapterTab("tag3"),
        chapterTab("tag4"),
        chapterTab("tag5")
    );
    private static final ResourceLocation PAGE_ARROW = texture("page_arrow");
    private static final ResourceLocation TRADE_MAP_TAB = texture("trade_map_tab");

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
        graphics.blit(TRADE_MAP_TAB, x, y, width, height, 0.0F, 0.0F, width, height, width, height);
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

        blitTabPart(graphics, textures.start(), x, y,
            PlayerShippingProfileLayout.CHAPTER_TAB_START_WIDTH,
            PlayerShippingProfileLayout.CHAPTER_TAB_START_WIDTH);
        int centralX = x
            + PlayerShippingProfileLayout.CHAPTER_TAB_START_WIDTH;
        blitTabPart(graphics, textures.central(), centralX, y,
            centralWidth,
            PlayerShippingProfileLayout.CHAPTER_TAB_CENTRAL_WIDTH);
        blitTabPart(graphics, textures.end(), centralX + centralWidth, y,
            PlayerShippingProfileLayout.CHAPTER_TAB_END_WIDTH,
            PlayerShippingProfileLayout.CHAPTER_TAB_END_WIDTH);

    }

    private static void blitTabPart(GuiGraphics graphics,
                                    ResourceLocation texture,
                                    int x, int y, int width,
                                    int textureWidth) {
        graphics.blit(texture, x, y, width,
            PlayerShippingProfileLayout.CHAPTER_TAB_HEIGHT,
            0.0F, 0.0F, textureWidth,
            PlayerShippingProfileLayout.CHAPTER_TAB_HEIGHT,
            textureWidth, PlayerShippingProfileLayout.CHAPTER_TAB_HEIGHT);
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
        int width = PlayerShippingProfileLayout.PAGE_ARROW_WIDTH;
        int height = PlayerShippingProfileLayout.PAGE_ARROW_HEIGHT;
        graphics.blit(PAGE_ARROW, x, y, width, height,
            0.0F, 0.0F, width, height, width, height);
    }

    private static void blitMirroredPageArrow(GuiGraphics graphics,
                                               int x, int y) {
        int width = PlayerShippingProfileLayout.PAGE_ARROW_WIDTH;
        int height = PlayerShippingProfileLayout.PAGE_ARROW_HEIGHT;
        graphics.blit(PAGE_ARROW, x, y, width, height,
            (float) width, 0.0F, -width, height, width, height);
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

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "textures/gui/player_shipping_profile/navigation/" + name
                + ".png");
    }

    private static ChapterTabTextures chapterTab(String tag) {
        String root = "chapter_tabs/" + tag + "/";
        return new ChapterTabTextures(texture(root + "start"),
            texture(root + "central"), texture(root + "end"));
    }

    private record ChapterTabTextures(ResourceLocation start,
                                      ResourceLocation central,
                                      ResourceLocation end) {
    }
}
