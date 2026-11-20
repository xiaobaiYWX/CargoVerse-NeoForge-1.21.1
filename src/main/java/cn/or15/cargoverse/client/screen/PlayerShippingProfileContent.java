package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable chapter and sub-page structure rendered by the shipping profile.
 */
public final class PlayerShippingProfileContent {
    private final List<Chapter> chapters;

    public PlayerShippingProfileContent(List<Chapter> chapters) {
        this.chapters = List.copyOf(chapters);
        if (this.chapters.isEmpty()) {
            throw new IllegalArgumentException(
                "Shipping profile must contain at least one chapter");
        }
        Set<String> chapterIds = new HashSet<>();
        for (Chapter chapter : this.chapters) {
            if (!chapterIds.add(chapter.id())) {
                throw new IllegalArgumentException(
                    "Duplicate shipping-profile chapter id: "
                        + chapter.id());
            }
        }
    }

    public int chapterCount() {
        return chapters.size();
    }

    public int subPageCount(int chapterIndex) {
        return chapter(chapterIndex).subPages().size();
    }

    public void render(GuiGraphics graphics, Font font, int bookLeft,
                       int bookTop, int chapterIndex, int subPageIndex,
                       PlayerShippingProfileViewData profile, int mouseX,
                       int mouseY, int scrollOffset) {
        SubPage subPage = chapter(chapterIndex).subPages().get(subPageIndex);
        renderBackground(subPage.background(), graphics, bookLeft, bookTop);
        renderPage(subPage.left(), graphics, font, bookLeft, bookTop,
            PlayerShippingProfileLayout.LEFT_PAGE, profile, mouseX, mouseY,
            scrollOffset);
        renderPage(subPage.right(), graphics, font, bookLeft, bookTop,
            PlayerShippingProfileLayout.RIGHT_PAGE, profile, mouseX, mouseY,
            scrollOffset);
    }

    private static void renderBackground(PageBackground background,
                                         GuiGraphics graphics, int bookLeft,
                                         int bookTop) {
        graphics.blit(background.texture(), bookLeft + background.x(),
            bookTop + background.y(), background.width(), background.height(),
            0.0F, 0.0F, background.width(), background.height(),
            background.width(), background.height());
    }

    private Chapter chapter(int chapterIndex) {
        return chapters.get(chapterIndex);
    }

    private static void renderPage(PageRenderer renderer,
                                   GuiGraphics graphics, Font font,
                                   int bookLeft, int bookTop,
                                   PlayerShippingProfileLayout.PageRegion region,
                                   PlayerShippingProfileViewData profile,
                                   int mouseX, int mouseY, int scrollOffset) {
        renderer.render(new PageCanvas(graphics, font,
            region.screenX(bookLeft, 0), region.screenY(bookTop, 0),
            region.width(), region.height(), mouseX, mouseY,
            Math.max(0, scrollOffset)), profile);
    }

    public record Chapter(String id, List<SubPage> subPages) {
        public Chapter {
            Objects.requireNonNull(id, "id");
            if (id.isBlank()) {
                throw new IllegalArgumentException(
                    "Chapter id must not be blank");
            }
            subPages = List.copyOf(subPages);
            if (subPages.isEmpty()) {
                throw new IllegalArgumentException(
                    "Chapter must contain at least one sub-page");
            }
        }
    }

    public record SubPage(PageBackground background,
                          PageRenderer left, PageRenderer right) {
        public SubPage {
            Objects.requireNonNull(background, "background");
            Objects.requireNonNull(left, "left");
            Objects.requireNonNull(right, "right");
        }
    }

    public record PageBackground(ResourceLocation texture, int x, int y,
                                 int width, int height) {
        public PageBackground {
            Objects.requireNonNull(texture, "texture");
            if (x < 0 || y < 0 || width <= 0 || height <= 0
                || x + width > PlayerShippingProfileLayout.BOOK_WIDTH
                || y + height > PlayerShippingProfileLayout.BOOK_HEIGHT) {
                throw new IllegalArgumentException(
                    "Page background must remain inside the book texture");
            }
        }
    }

    @FunctionalInterface
    public interface PageRenderer {
        void render(PageCanvas canvas, PlayerShippingProfileViewData profile);
    }

    /**
     * A page-local drawing surface. Local coordinate (0, 0) is the safe
     * area's top-left corner.
     */
    public record PageCanvas(GuiGraphics graphics, Font font,
                             int originX, int originY,
                             int width, int height, int mouseX, int mouseY,
                             int scrollOffset) {
        public PageCanvas {
            Objects.requireNonNull(graphics, "graphics");
            Objects.requireNonNull(font, "font");
        }

        public int screenX(int localX) {
            return originX + localX;
        }

        public int screenY(int localY) {
            return originY + localY;
        }

        public boolean isMouseOver(int localX, int localY, int areaWidth,
                                   int areaHeight) {
            return mouseX >= screenX(localX)
                && mouseX < screenX(localX + areaWidth)
                && mouseY >= screenY(localY)
                && mouseY < screenY(localY + areaHeight);
        }

        public void buttonFeedback(int x, int y, int width, int height) {
            GuiButtonFeedback.draw(graphics, screenX(x), screenY(y), width, height, isMouseOver(x, y, width, height));
        }

        public void drawCentered(Component text, int localY, int color) {
            drawCentered(text, 0, localY, color);
        }

        public void drawCentered(Component text, int localXOffset,
                                 int localY, int color) {
            int localX = (width - font.width(text)) / 2 + localXOffset;
            graphics.drawString(font, text, screenX(localX), screenY(localY),
                color, false);
        }

        public void drawScaled(Component text, int localX, int localY,
                               float scale, int color) {
            graphics.pose().pushPose();
            try {
                graphics.pose().translate(screenX(localX), screenY(localY),
                    0.0F);
                graphics.pose().scale(scale, scale, 1.0F);
                graphics.drawString(font, text, 0, 0, color, false);
            } finally {
                graphics.pose().popPose();
            }
        }

        public void drawScaledCenteredAt(Component text, int centerX,
                                         int localY, float scale, int color) {
            int scaledWidth = Math.round(font.width(text) * scale);
            drawScaled(text, centerX - scaledWidth / 2, localY, scale, color);
        }

        public void drawScaledWrapped(Component text, int localX, int localY,
                                      int areaWidth, int areaHeight,
                                      float scale, int color) {
            if (scale <= 0.0F || areaWidth <= 0 || areaHeight <= 0) return;
            int sourceWidth = Math.max(1,
                (int) Math.floor(areaWidth / scale));
            List<FormattedCharSequence> lines = font.split(text, sourceWidth);
            int lineStep = font.lineHeight + 1;
            int maximumLines = Math.max(1,
                (int) Math.floor(areaHeight / (lineStep * scale)));
            graphics.pose().pushPose();
            try {
                graphics.pose().translate(screenX(localX), screenY(localY),
                    0.0F);
                graphics.pose().scale(scale, scale, 1.0F);
                for (int index = 0;
                     index < Math.min(lines.size(), maximumLines); index++) {
                    graphics.drawString(font, lines.get(index), 0,
                        index * lineStep, color, false);
                }
            } finally {
                graphics.pose().popPose();
            }
        }
    }
}
