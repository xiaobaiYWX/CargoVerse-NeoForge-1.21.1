package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.CargoVerseMod;
import com.mojang.blaze3d.systems.RenderSystem;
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
            drawPageArrow(graphics, bookLeft, bookTop, true);
        }
        if (showNext) {
            drawPageArrow(graphics, bookLeft, bookTop, false);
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
                : PlayerShippingProfileLayout.CHAPTER_TAB_HOVER_EXTENSION;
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
        boolean hovered = isTradeMapTabAt(mouseX, mouseY, bookLeft, bookTop);
        // Flush before changing the shader tint: queued book/page quads must
        // not receive the tab's hover color.
        graphics.flush();
        if (hovered) {
            RenderSystem.setShaderColor(1.25F, 1.25F, 1.25F, 1.0F);
        }
        try {
            int width = PlayerShippingProfileLayout.TRADE_MAP_TAB_WIDTH;
            int height = PlayerShippingProfileLayout.TRADE_MAP_TAB_HEIGHT;
            graphics.blit(TRADE_MAP_TAB,
                bookLeft + PlayerShippingProfileLayout.TRADE_MAP_TAB_X,
                bookTop + PlayerShippingProfileLayout.TRADE_MAP_TAB_Y,
                width, height, 0.0F, 0.0F, width, height, width, height);
            graphics.flush();
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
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
        boolean selected = chapter == selectedChapter;
        int hoverAreaExtension = selected
            ? PlayerShippingProfileLayout.CHAPTER_TAB_SELECTED_EXTENSION
            : PlayerShippingProfileLayout.CHAPTER_TAB_HOVER_EXTENSION;
        boolean hovered = isInside(mouseX, mouseY,
            x - hoverAreaExtension, y,
            PlayerShippingProfileLayout.CHAPTER_TAB_WIDTH
                + hoverAreaExtension,
            PlayerShippingProfileLayout.CHAPTER_TAB_HEIGHT);
        int extension = selected
            ? PlayerShippingProfileLayout.CHAPTER_TAB_SELECTED_EXTENSION
            : hovered
                ? PlayerShippingProfileLayout.CHAPTER_TAB_HOVER_EXTENSION
                : 0;
        drawChapterTabParts(graphics, x - extension, y, extension, hovered,
            CHAPTER_TABS.get(chapter));
    }

    private static void drawChapterTabParts(GuiGraphics graphics,
                                            int x, int y, int extension,
                                            boolean hovered,
                                            ChapterTabTextures textures) {
        int centralWidth = PlayerShippingProfileLayout.CHAPTER_TAB_CENTRAL_WIDTH
            + extension;
        if (hovered) {
            RenderSystem.setShaderColor(1.25F, 1.25F, 1.25F, 1.0F);
        }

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

        if (hovered) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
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
                                      int bookTop, boolean previous) {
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
