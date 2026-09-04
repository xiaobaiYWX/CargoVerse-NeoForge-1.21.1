package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.CargoVerseMod;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws and hit-tests chapter tabs and sub-page arrows.
 */
final class PlayerShippingProfileNavigationControls {
    private static final ResourceLocation CHAPTER_TAB_START =
        texture("chapter_tab_start");
    private static final ResourceLocation CHAPTER_TAB_CENTRAL =
        texture("chapter_tab_central");
    private static final ResourceLocation CHAPTER_TAB_END =
        texture("chapter_tab_end");
    private static final ResourceLocation PAGE_ARROW = texture("page_arrow");

    void render(GuiGraphics graphics, int bookLeft, int bookTop,
                int mouseX, int mouseY, int chapterCount,
                int selectedChapter, boolean showPrevious,
                boolean showNext) {
        for (int chapter = 0; chapter < chapterCount; chapter++) {
            drawChapterTab(graphics, bookLeft, bookTop, mouseX, mouseY,
                chapter, selectedChapter);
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
        for (int chapter = 0; chapter < chapterCount; chapter++) {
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
        drawChapterTabParts(graphics, x - extension, y, extension, hovered);
    }

    private static void drawChapterTabParts(GuiGraphics graphics,
                                            int x, int y, int extension,
                                            boolean hovered) {
        int centralWidth = PlayerShippingProfileLayout.CHAPTER_TAB_CENTRAL_WIDTH
            + extension;
        if (hovered) {
            RenderSystem.setShaderColor(1.25F, 1.25F, 1.25F, 1.0F);
        }

        blitTabPart(graphics, CHAPTER_TAB_START, x, y,
            PlayerShippingProfileLayout.CHAPTER_TAB_START_WIDTH,
            PlayerShippingProfileLayout.CHAPTER_TAB_START_WIDTH);
        int centralX = x
            + PlayerShippingProfileLayout.CHAPTER_TAB_START_WIDTH;
        blitTabPart(graphics, CHAPTER_TAB_CENTRAL, centralX, y,
            centralWidth,
            PlayerShippingProfileLayout.CHAPTER_TAB_CENTRAL_WIDTH);
        blitTabPart(graphics, CHAPTER_TAB_END, centralX + centralWidth, y,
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
}
