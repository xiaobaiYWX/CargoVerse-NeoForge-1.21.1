package cn.or15.cargoverse.client.handbook;

import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import cn.or15.cargoverse.client.gui.GuiTextLayout;
import cn.or15.cargoverse.client.screen.PlayerShippingProfileLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import static cn.or15.cargoverse.client.handbook.HandbookLayout.*;
import static cn.or15.cargoverse.client.gui.GuiTextLayout.Alignment.*;

/** Article-only drawing/interaction. The host still owns book animation, tabs and closing. */
public final class HandbookArticleReader {
    public enum Navigation { NONE, FORWARD, BACK }
    private static final ResourceLocation PAPER = ResourceLocation.fromNamespaceAndPath("cargoverse",
        "textures/gui/player_shipping_profile/page_turn/blank_page.png");
    private static final String LANG = HandbookCategory.LANGUAGE_PREFIX;
    private static final int INK = 0xFF70451F;
    private static final int MUTED = 0xFF936A40;
    static final int BACK_SIZE = 10;
    static final int BACK_GAP = 2;
    static final int FOOTER_Y = 190;
    private final HandbookReadingState reading = new HandbookReadingState();
    private HandbookLayout layout;
    private GuiTextLayout titleLayout;
    private HandbookDocument document;
    private long revision = -1;
    private Font measuredFont;
    private Picture enlarged;
    private boolean debug;

    public boolean isOpen() { return reading.isOpen(); }
    public HandbookReadingState.Position position() { return reading.position(); }
    public void restore(HandbookReadingState.Position position) {
        reading.restore(position); layout = null; document = null; enlarged = null;
    }
    public void copySessionFrom(HandbookArticleReader other) {
        reading.restore(other.position()); layout = other.layout; titleLayout = other.titleLayout; document = other.document;
        revision = other.revision; measuredFont = other.measuredFont; enlarged = other.enlarged; debug = other.debug;
    }
    public void open(ResourceLocation id, Font font) {
        if (HandbookClient.INSTANCE.view().get(id) == null) return;
        reading.open(id); enlarged = null; prepare(font);
    }
    public void home() { reading.home(); enlarged = null; }
    public void toggleDebug() { debug = !debug; }
    public boolean imageOpen() { return enlarged != null; }
    public void closeImage() { enlarged = null; }

    public void prepare(Font font) {
        if (!reading.isOpen()) return;
        var client = HandbookClient.INSTANCE;
        long currentRevision = client.revision();
        if (layout != null && revision == currentRevision && measuredFont == font
            && document.id().equals(reading.current().id())) return;
        document = client.view().get(reading.current().id());
        if (document == null) { home(); return; }
        layout = client.layout(document.id(), font);
        titleLayout = GuiTextLayout.fit(font.getSplitter(), font.lineHeight, Component.literal(document.title()),
            WIDTH, BODY_TOP - 2, 1.25F, 0.9F);
        int page = layout.pageFor(reading.current().anchor(), reading.current().page()) & ~1;
        reading.update(page, layout.pages().get(page).anchor());
        if (revision != currentRevision) enlarged = null;
        revision = currentRevision; measuredFont = font;
    }

    public boolean hasPrevious(Font font) { prepare(font); return isOpen() && reading.current().page() >= 2; }
    public boolean hasNext(Font font) {
        prepare(font); return isOpen() && reading.current().page() + 2 < layout.pages().size();
    }
    public void turn(int direction, Font font) {
        prepare(font);
        if (!isOpen()) return;
        int page = Math.clamp(reading.current().page() + direction * 2, 0, (layout.pages().size() - 1) & ~1);
        reading.update(page, layout.pages().get(page).anchor());
    }

    public void render(GuiGraphics graphics, Font font, int bookLeft, int bookTop, int mouseX, int mouseY) {
        prepare(font);
        if (!isOpen()) return;
        graphics.blit(PAPER, bookLeft + 27, bookTop + 12, 295, 222,
            0.0F, 0.0F, 293, 222, 293, 222);
        for (int side = 0; side < 2; side++) {
            int index = reading.current().page() + side;
            if (index >= layout.pages().size()) continue;
            var region = side == 0 ? PlayerShippingProfileLayout.LEFT_PAGE : PlayerShippingProfileLayout.RIGHT_PAGE;
            int x = region.screenX(bookLeft, 0), y = region.screenY(bookTop, 0);
            drawPage(graphics, font, layout.pages().get(index), x, y, mouseX, mouseY);
            var page = pageLabel(font, index);
            int pageWidth = page.width(font.getSplitter());
            page.draw(graphics, font, x + pageNumberX(side, pageWidth), y + FOOTER_Y,
                pageWidth, BACK_SIZE, CENTER_LEFT, MUTED);
            drawBack(graphics, x + backX(side, pageWidth), y + FOOTER_Y, mouseX, mouseY);
            if (debug) {
                graphics.renderOutline(x, y + BODY_TOP, WIDTH, BODY_HEIGHT, 0xFF00AA88);
                graphics.renderOutline(x, y, WIDTH, 28, 0xFFAA8800);
                graphics.renderOutline(x, y + 190, WIDTH, 10, 0xFFAA8800);
            }
        }
        if (debug) graphics.drawString(font, document.id() + " [F8]", 4, 4, 0xFFFFFFFF, true);
    }

    private void drawPage(GuiGraphics graphics, Font font, Page page, int x, int y, int mouseX, int mouseY) {
        titleLayout.draw(graphics, font, x, y, WIDTH, BODY_TOP - 2, TOP_LEFT, INK);
        for (Element element : page.elements()) {
            if (element instanceof Box box) {
                graphics.fill(x + box.x(), y + box.y(), x + box.x() + box.width(), y + box.y() + box.height(),
                    box.warning() ? 0x30B44825 : 0x2070451F);
                graphics.renderOutline(x + box.x(), y + box.y(), box.width(), box.height(),
                    box.warning() ? 0xFF984528 : 0xFFAA8050);
            } else if (element instanceof Text text) {
                drawLine(graphics, font, text.line(), x + text.x(), y + text.y());
            } else if (element instanceof Picture image) {
                drawPicture(graphics, image, x + image.x(), y + image.y(), image.width(), image.height());
                if (!image.info().missing()) GuiButtonFeedback.draw(graphics, x + image.x(), y + image.y(),
                    image.width(), image.height(), inside(mouseX, mouseY, x + image.x(), y + image.y(), image.width(), image.height()));
            }
            if (debug) graphics.renderOutline(x + element.x(), y + element.y(),
                Math.max(1, element.width()), element.height(), 0x888800CC);
        }
    }

    private static void drawLine(GuiGraphics graphics, Font font, HandbookTextLayout.Line line, int x, int y) {
        for (var run : line.runs()) {
            var span = run.span();
            boolean valid = span.link() == null || (span.ponder() ? HandbookPonderLinks.available(span.link())
                : HandbookClient.INSTANCE.view().get(span.link()) != null);
            int color = span.link() != null ? valid ? 0xFF2F625D : 0xFFAA4433 : span.code() ? MUTED : INK;
            var component = Component.literal(span.text()).withStyle(Style.EMPTY.withBold(span.bold()).withUnderlined(span.link() != null));
            if (span.code()) graphics.fill(x, y - 1, x + run.width(), y + font.lineHeight, 0x1870451F);
            graphics.drawString(font, component, x, y, color, false);
            x += run.width();
        }
    }

    private static void drawPicture(GuiGraphics graphics, Picture image, int x, int y, int width, int height) {
        if (image.info().missing()) {
            graphics.fill(x, y, x + width, y + height, 0x4070451F);
            graphics.renderOutline(x, y, width, height, 0xFFAA4433);
            return;
        }
        graphics.blit(image.texture(), x, y, width, height, 0.0F, 0.0F,
            image.info().width(), image.info().height(), image.info().width(), image.info().height());
    }

    public void tooltip(GuiGraphics graphics, Font font, int bookLeft, int bookTop, int mouseX, int mouseY) {
        if (!isOpen() || enlarged != null) return;
        if (backAt(mouseX, mouseY, bookLeft, bookTop, font)) {
            graphics.renderTooltip(font, Component.translatable(LANG + "back"), mouseX, mouseY);
            return;
        }
        Element element = elementAt(mouseX, mouseY, bookLeft, bookTop);
        if (debug && element != null) {
            graphics.renderTooltip(font, Component.literal(document.source() + ":" + element.anchor().line()), mouseX, mouseY);
        } else if (element instanceof Picture image) {
            graphics.renderTooltip(font, Component.translatable(LANG + (image.info().missing() ? "missing_image" : "enlarge_image")), mouseX, mouseY);
        } else {
            Hit hit = hitAt(mouseX, mouseY, bookLeft, bookTop);
            ResourceLocation link = hit == null ? null : hit.link();
            if (link != null && hit.ponder()) {
                graphics.renderTooltip(font, HandbookPonderLinks.tooltip(link), mouseX, mouseY);
                return;
            }
            if (link != null) {
                var target = HandbookClient.INSTANCE.view().get(link);
                graphics.renderTooltip(font, target == null ? Component.translatable(LANG + "missing_link", link.toString())
                    : Component.literal(target.title()), mouseX, mouseY);
            } else {
                for (var region : java.util.List.of(PlayerShippingProfileLayout.LEFT_PAGE, PlayerShippingProfileLayout.RIGHT_PAGE)) {
                    if (inside(mouseX, mouseY, region.screenX(bookLeft, 0), region.screenY(bookTop, 0), WIDTH, 25)) {
                        graphics.renderTooltip(font, Component.literal(document.title()), mouseX, mouseY); break;
                    }
                }
            }
        }
    }

    /** The host supplies the animation; opening an image must not turn the book. */
    public Navigation click(double mouseX, double mouseY, int bookLeft, int bookTop, Font font) {
        if (!isOpen() || enlarged != null) return Navigation.NONE;
        if (backAt(mouseX, mouseY, bookLeft, bookTop, font)) { home(); return Navigation.BACK; }
        Hit hit = hitAt(mouseX, mouseY, bookLeft, bookTop);
        ResourceLocation link = hit == null ? null : hit.link();
        if (link != null && hit.ponder()) {
            HandbookPonderLinks.open(link); return Navigation.NONE;
        }
        if (link != null && HandbookClient.INSTANCE.view().get(link) != null) {
            if (reading.current().id().equals(link)) return Navigation.NONE;
            open(link, font); return Navigation.FORWARD;
        }
        Element element = elementAt(mouseX, mouseY, bookLeft, bookTop);
        if (element instanceof Picture picture && !picture.info().missing()) enlarged = picture;
        return Navigation.NONE;
    }

    private Element elementAt(double mouseX, double mouseY, int bookLeft, int bookTop) {
        Hit hit = hitAt(mouseX, mouseY, bookLeft, bookTop);
        return hit == null ? null : hit.element();
    }

    private Hit hitAt(double mouseX, double mouseY, int bookLeft, int bookTop) {
        if (layout == null) return null;
        for (int side = 0; side < 2; side++) {
            int page = reading.current().page() + side;
            if (page >= layout.pages().size()) continue;
            var region = side == 0 ? PlayerShippingProfileLayout.LEFT_PAGE : PlayerShippingProfileLayout.RIGHT_PAGE;
            Hit hit = layout.pages().get(page).hit(mouseX - region.screenX(bookLeft, 0), mouseY - region.screenY(bookTop, 0));
            if (hit != null) return hit;
        }
        return null;
    }

    public void renderImage(GuiGraphics graphics, Font font, int width, int height, int mouseX, int mouseY) {
        if (enlarged == null) return;
        graphics.fill(0, 0, width, height, 0xE0201A12);
        double scale = Math.min(Math.max(1, width - 40) / (double) enlarged.info().width(),
            Math.max(1, height - 70) / (double) enlarged.info().height());
        int pictureWidth = Math.max(1, (int) Math.floor(enlarged.info().width() * scale));
        int pictureHeight = Math.max(1, (int) Math.floor(enlarged.info().height() * scale));
        drawPicture(graphics, enlarged, (width - pictureWidth) / 2, (height - 20 - pictureHeight) / 2, pictureWidth, pictureHeight);
        GuiTextLayout.drawFitted(graphics, font, Component.literal(enlarged.caption()),
            20, height - 28, width - 40, 22, 1.0F, 0.8F, TOP_LEFT, 0xFFE9D4A3);
        graphics.fill(width - 24, 6, width - 6, 24, 0xFF604326);
        GuiTextLayout.drawFitted(graphics, font, Component.literal("×"),
            width - 24, 6, 18, 18, 1.0F, 1.0F, CENTER, 0xFFFFFFFF);
        GuiButtonFeedback.draw(graphics, width - 24, 6, 18, 18, inside(mouseX, mouseY, width - 24, 6, 18, 18));
    }

    public void clickImage(double x, double y, int width) {
        if (inside(x, y, width - 24, 6, 18, 18)) enlarged = null;
    }

    private static void drawBack(GuiGraphics graphics, int x, int y, int mouseX, int mouseY) {
        HandbookArtwork.BACK.draw(graphics, HandbookArtwork.ATLAS, x, y);
        GuiButtonFeedback.draw(graphics, x, y, BACK_SIZE, BACK_SIZE, inside(mouseX, mouseY, x, y, BACK_SIZE, BACK_SIZE));
    }

    private GuiTextLayout pageLabel(Font font, int index) {
        var text = Component.literal((index + 1) + " / " + layout.pages().size());
        return GuiTextLayout.fit(font.getSplitter(), font.lineHeight, text,
            WIDTH - BACK_SIZE - BACK_GAP, BACK_SIZE, 1.0F, 0.75F);
    }

    private boolean backAt(double mouseX, double mouseY, int bookLeft, int bookTop, Font font) {
        if (layout == null) return false;
        for (int side = 0; side < 2; side++) {
            int index = reading.current().page() + side;
            if (index >= layout.pages().size()) continue;
            var region = side == 0 ? PlayerShippingProfileLayout.LEFT_PAGE : PlayerShippingProfileLayout.RIGHT_PAGE;
            if (isBackAt(side, pageLabel(font, index).width(font.getSplitter()), mouseX - region.screenX(bookLeft, 0),
                mouseY - region.screenY(bookTop, 0))) return true;
        }
        return false;
    }

    private static boolean inside(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    static int pageNumberX(int side, int textWidth) { return side == 0 ? 0 : WIDTH - textWidth; }
    static int backX(int side, int textWidth) {
        return side == 0 ? textWidth + BACK_GAP : pageNumberX(side, textWidth) - BACK_GAP - BACK_SIZE;
    }
    static boolean isBackAt(int side, int textWidth, double x, double y) {
        return inside(x, y, backX(side, textWidth), FOOTER_Y, BACK_SIZE, BACK_SIZE);
    }
}
