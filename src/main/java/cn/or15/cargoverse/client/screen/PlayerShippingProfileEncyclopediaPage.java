package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.handbook.HandbookCategory;
import cn.or15.cargoverse.client.handbook.HandbookClient;
import cn.or15.cargoverse.client.handbook.HandbookDocument;
import cn.or15.cargoverse.client.handbook.HandbookLibrary;
import cn.or15.cargoverse.client.handbook.HandbookArticleReader;
import cn.or15.cargoverse.client.handbook.HandbookReadingState;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.function.Supplier;

/** Hand-designed chapter-five index; article layout remains a separate concern. */
final class PlayerShippingProfileEncyclopediaPage {
    static final int CHAPTER_INDEX = 4;
    static final int ICON_WIDTH = 38;
    static final int BUTTON_LEFT = 2;
    static final int BUTTON_TOP = 30;
    static final int BUTTON_COLUMN_STEP = 44;
    static final int BUTTON_ROW_STEP = 70;
    static final int LIST_TOP = 73;
    static final int LIST_BOTTOM = 160;
    static final int ENTRY_HEIGHT = 12;
    static final int ROW_HEIGHT = 15;
    private static final int LIST_LEFT = 9;
    private static final int LIST_RIGHT = 123;
    private static final ResourceLocation ENTRY_BACKGROUND = ResourceLocation.fromNamespaceAndPath(
        "cargoverse", "textures/gui/player_shipping_profile/encyclopedia/entry_button.png");
    private static final int INK = 0xFF70451F;
    private static final int MUTED = 0xFF936A40;
    private static final String LANG = HandbookCategory.LANGUAGE_PREFIX;
    private static final HandbookCategory[] CATEGORIES = HandbookCategory.values();
    private HandbookCategory selected;
    private int scroll;
    private final Supplier<HandbookLibrary.View> catalog;
    private final HandbookArticleReader reader = new HandbookArticleReader();

    PlayerShippingProfileEncyclopediaPage() { this(HandbookClient.INSTANCE::view); }
    PlayerShippingProfileEncyclopediaPage(Supplier<HandbookLibrary.View> catalog) { this.catalog = catalog; }
    HandbookArticleReader reader() { return reader; }

    private List<HandbookDocument> entries() {
        return selected == null ? List.of() : catalog.get().entries(selected);
    }

    private void clampScroll() { scroll = Math.clamp(scroll, 0, maximumScroll(entries().size())); }

    void renderLeft(PlayerShippingProfileContent.PageCanvas canvas,
                    PlayerShippingProfileViewData profile) {
        canvas.drawScaledCenteredAt(Component.translatable(LANG + "title"),
            66, 10, 1.0F, INK);
        for (HandbookCategory category : CATEGORIES) {
            int x = buttonX(category);
            int y = buttonY(category);
            boolean hovered = canvas.isMouseOver(x, y, ICON_WIDTH, category.iconHeight());
            drawIcon(canvas, category, x, y, hovered ? 1.2F : 1.0F);
            if (category == selected) {
                canvas.graphics().renderOutline(canvas.screenX(x - 1),
                    canvas.screenY(y - 1), ICON_WIDTH + 2,
                    category.iconHeight() + 2, 0xFFB27E35);
            }
            Component label = Component.translatable(category.titleKey());
            drawFitted(canvas, label, x + ICON_WIDTH / 2, y + 43, 42, 0.65F);
        }
    }

    void renderRight(PlayerShippingProfileContent.PageCanvas canvas,
                     PlayerShippingProfileViewData profile) {
        if (selected == null) {
            canvas.drawScaledCenteredAt(Component.translatable(LANG + "choose_category"),
                64, 112, 0.65F, MUTED);
            return;
        }
        clampScroll();
        List<HandbookDocument> articles = entries();
        drawIcon(canvas, selected, 4, 8, 1.0F);
        canvas.drawScaledWrapped(Component.translatable(selected.titleKey()),
            48, 11, 78, 16, 0.75F, INK);
        canvas.drawScaledWrapped(Component.translatable(selected.summaryKey()),
            48, 30, 78, 23, 0.6F, INK);
        canvas.drawScaledCenteredAt(Component.translatable(LANG + "topics"),
            66, 62, 0.75F, INK);
        canvas.graphics().enableScissor(canvas.screenX(LIST_LEFT), canvas.screenY(LIST_TOP),
            canvas.screenX(LIST_RIGHT), canvas.screenY(LIST_BOTTOM));
        try {
            if (articles.isEmpty()) {
                canvas.drawScaledCenteredAt(Component.translatable(LANG + "empty_category"), 64, 104, 0.7F, MUTED);
            }
            for (int index = 0; index < articles.size(); index++) {
                int y = LIST_TOP + index * ROW_HEIGHT - scroll;
                if (y + ENTRY_HEIGHT <= LIST_TOP || y >= LIST_BOTTOM) continue;
                Component name = Component.literal(articles.get(index).title());
                drawEntryBackground(canvas, y);
                var icon = articles.get(index).icon();
                var item = icon == null ? net.minecraft.world.item.Items.BOOK
                    : net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(icon)
                        .orElse(net.minecraft.world.item.Items.BOOK);
                canvas.graphics().pose().pushPose();
                canvas.graphics().pose().translate(canvas.screenX(LIST_LEFT + 1), canvas.screenY(y + 1), 0);
                canvas.graphics().pose().scale(0.625F, 0.625F, 1);
                canvas.graphics().renderItem(new net.minecraft.world.item.ItemStack(item), 0, 0);
                canvas.graphics().pose().popPose();
                // Reserve space for the enlarged item on the left and the texture's arrow on the right.
                canvas.drawScaled(fitted(canvas.font(), name, LIST_RIGHT - LIST_LEFT - 24, 0.7F),
                    LIST_LEFT + 14, y + 3, 0.7F, INK);
            }
        } finally {
            canvas.graphics().disableScissor();
        }
        renderScrollbar(canvas);
    }

    void renderTooltip(GuiGraphics graphics, Font font, int bookLeft, int bookTop,
                       int mouseX, int mouseY) {
        HandbookCategory hovered = categoryAt(mouseX, mouseY, bookLeft, bookTop);
        if (hovered != null) {
            graphics.renderTooltip(font, Component.translatable(hovered.titleKey()), mouseX, mouseY);
            return;
        }
        int topic = topicAt(mouseX, mouseY, bookLeft, bookTop);
        if (topic >= 0) {
            graphics.renderTooltip(font, Component.literal(entries().get(topic).title()), mouseX, mouseY);
        }
    }

    boolean select(HandbookCategory category) {
        if (category == null || category == selected) return false;
        selected = category;
        scroll = 0;
        return true;
    }

    Position position() {
        return new Position(selected == null ? "" : selected.id(), scroll, reader.position());
    }

    void restore(Position position) {
        selected = position == null ? null : HandbookCategory.byId(position.categoryId());
        scroll = selected == null ? 0 : Math.clamp(position.scroll(), 0, maximumScroll(entries().size()));
        reader.restore(position == null ? null : position.reader());
    }

    void scroll(double direction) {
        if (selected == null || direction == 0 || !Double.isFinite(direction)) return;
        int delta = direction > 0 ? -ROW_HEIGHT : ROW_HEIGHT;
        scroll = Math.clamp(scroll + delta, 0, maximumScroll(entries().size()));
    }

    static int maximumScroll(int topicCount) {
        return (int) Math.clamp((long) Math.max(0, topicCount) * ROW_HEIGHT - (ROW_HEIGHT - ENTRY_HEIGHT)
            - (LIST_BOTTOM - LIST_TOP), 0L, Integer.MAX_VALUE);
    }

    static HandbookCategory categoryAt(double mouseX, double mouseY, int bookLeft, int bookTop) {
        var page = PlayerShippingProfileLayout.LEFT_PAGE;
        double x = mouseX - page.screenX(bookLeft, 0);
        double y = mouseY - page.screenY(bookTop, 0);
        for (HandbookCategory category : CATEGORIES) {
            if (x >= buttonX(category) && x < buttonX(category) + ICON_WIDTH
                && y >= buttonY(category) && y < buttonY(category) + category.iconHeight()) {
                return category;
            }
        }
        return null;
    }

    static boolean isListAt(double mouseX, double mouseY, int bookLeft, int bookTop) {
        var page = PlayerShippingProfileLayout.RIGHT_PAGE;
        double x = mouseX - page.screenX(bookLeft, 0);
        double y = mouseY - page.screenY(bookTop, 0);
        return x >= LIST_LEFT && x < LIST_RIGHT && y >= LIST_TOP && y < LIST_BOTTOM;
    }

    int topicAt(double mouseX, double mouseY, int bookLeft, int bookTop) {
        if (selected == null || !isListAt(mouseX, mouseY, bookLeft, bookTop)) return -1;
        clampScroll();
        int y = (int) Math.floor(mouseY - PlayerShippingProfileLayout.RIGHT_PAGE.screenY(bookTop, 0));
        int offset = y - LIST_TOP + scroll;
        if (offset % ROW_HEIGHT >= ENTRY_HEIGHT) return -1;
        int index = offset / ROW_HEIGHT;
        return index < entries().size() ? index : -1;
    }

    ResourceLocation entryAt(double mouseX, double mouseY, int bookLeft, int bookTop) {
        int index = topicAt(mouseX, mouseY, bookLeft, bookTop);
        return index < 0 ? null : entries().get(index).id();
    }

    private void renderScrollbar(PlayerShippingProfileContent.PageCanvas canvas) {
        int maximum = maximumScroll(entries().size());
        if (maximum == 0) return;
        int height = LIST_BOTTOM - LIST_TOP;
        int thumbHeight = Math.max(10, height * height / (height + maximum));
        int thumbY = LIST_TOP + (height - thumbHeight) * scroll / maximum;
        canvas.graphics().fill(canvas.screenX(124), canvas.screenY(LIST_TOP),
            canvas.screenX(125), canvas.screenY(LIST_BOTTOM), 0x4070451F);
        canvas.graphics().fill(canvas.screenX(124), canvas.screenY(thumbY),
            canvas.screenX(125), canvas.screenY(thumbY + thumbHeight), 0xA070451F);
    }

    private static int buttonX(HandbookCategory category) {
        return BUTTON_LEFT + category.ordinal() % 3 * BUTTON_COLUMN_STEP;
    }

    private static int buttonY(HandbookCategory category) {
        return BUTTON_TOP + category.ordinal() / 3 * BUTTON_ROW_STEP;
    }

    private static void drawEntryBackground(PlayerShippingProfileContent.PageCanvas canvas, int y) {
        var graphics = canvas.graphics();
        float brightness = canvas.isMouseOver(LIST_LEFT, y, LIST_RIGHT - LIST_LEFT, ENTRY_HEIGHT) ? 1.2F : 1.0F;
        graphics.flush();
        RenderSystem.setShaderColor(brightness, brightness, brightness, 1.0F);
        try {
            graphics.blit(ENTRY_BACKGROUND, canvas.screenX(LIST_LEFT), canvas.screenY(y),
                114, ENTRY_HEIGHT, 0.0F, 0.0F, 114, ENTRY_HEIGHT, 114, ENTRY_HEIGHT);
            graphics.flush();
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static void drawIcon(PlayerShippingProfileContent.PageCanvas canvas,
                                 HandbookCategory category, int x, int y, float brightness) {
        var graphics = canvas.graphics();
        // Flush both sides of tint changes so queued paper/text never inherit it.
        graphics.flush();
        RenderSystem.setShaderColor(brightness, brightness, brightness, 1.0F);
        try {
            graphics.blit(category.icon(), canvas.screenX(x), canvas.screenY(y),
                ICON_WIDTH, category.iconHeight(), 0.0F, 0.0F,
                ICON_WIDTH, category.iconHeight(), ICON_WIDTH, category.iconHeight());
            graphics.flush();
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static void drawFitted(PlayerShippingProfileContent.PageCanvas canvas,
                                   Component text, int centerX, int y, int width, float scale) {
        canvas.drawScaledCenteredAt(fitted(canvas.font(), text, width, scale), centerX, y, scale, INK);
    }

    private static Component fitted(Font font, Component text, int width, float scale) {
        int available = (int) Math.floor(width / scale);
        if (font.width(text) <= available) return text;
        return Component.literal(font.plainSubstrByWidth(text.getString(),
            Math.max(0, available - font.width("…"))) + "…");
    }

    record Position(String categoryId, int scroll, HandbookReadingState.Position reader) {
        Position(String categoryId, int scroll) { this(categoryId, scroll, null); }
    }
}
