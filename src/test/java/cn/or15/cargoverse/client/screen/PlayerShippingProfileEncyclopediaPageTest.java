package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.handbook.HandbookCategory;
import cn.or15.cargoverse.client.handbook.HandbookLibrary;
import net.minecraft.resources.ResourceLocation;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PlayerShippingProfileEncyclopediaPageTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/cargoverse");
    private static final int BOOK_LEFT = 100;
    private static final int BOOK_TOP = 200;

    @Test
    void fifthChapterHasOneHomeSpreadAndTheTradeMapStaysLast() {
        var content = PlayerShippingProfileContentCatalog.create(
            PlayerShippingProfileViewData.unregistered(UUID.randomUUID(), "Player"));
        assertEquals(6, content.chapterCount());
        assertEquals(1, content.subPageCount(PlayerShippingProfileEncyclopediaPage.CHAPTER_INDEX));
        assertEquals(5, PlayerShippingProfileContentCatalog.TRADE_MAP_CHAPTER_INDEX);
        assertEquals(1, content.subPageCount(5));
    }

    @Test
    void requiresAnExplicitCategorySelection() {
        var home = home();
        assertEquals("", home.position().categoryId());
        assertEquals(-1, home.topicAt(rightX(10), rightY(80), BOOK_LEFT, BOOK_TOP));
        home.scroll(-1);
        assertEquals(0, home.position().scroll());
        assertFalse(home.select(null));
        assertTrue(home.select(HandbookCategory.GETTING_STARTED));
        assertEquals("getting_started", home.position().categoryId());
        assertFalse(home.select(HandbookCategory.GETTING_STARTED));
    }

    @Test
    void allSixIconsUseTheSamePlacementForDrawingAndHitTesting() {
        assertEquals(6, HandbookCategory.values().length);
        for (HandbookCategory category : HandbookCategory.values()) {
            int x = PlayerShippingProfileEncyclopediaPage.BUTTON_LEFT
                + category.ordinal() % 3 * PlayerShippingProfileEncyclopediaPage.BUTTON_COLUMN_STEP;
            int y = PlayerShippingProfileEncyclopediaPage.BUTTON_TOP
                + category.ordinal() / 3 * PlayerShippingProfileEncyclopediaPage.BUTTON_ROW_STEP;
            assertSame(category, categoryAt(x, y));
            assertSame(category, categoryAt(x + 37.99, y + category.iconHeight() - 0.01));
            assertNull(categoryAt(x + 38, y));
            assertNull(categoryAt(x, y + category.iconHeight()));
            assertNull(categoryAt(x - 0.01, y));
            assertNull(categoryAt(x, y - 0.01));
            assertTrue(x + 38 <= PlayerShippingProfileLayout.LEFT_PAGE.width());
            assertTrue(y + category.iconHeight() + 50 <= PlayerShippingProfileLayout.LEFT_PAGE.height());
        }
        assertNull(categoryAt(50, 90));
        // The 38px anchor icon must not borrow the 39th row of the other icons.
        assertNull(categoryAt(2, PlayerShippingProfileEncyclopediaPage.BUTTON_TOP + 38));
        assertNull(categoryAt(1.99, PlayerShippingProfileEncyclopediaPage.BUTTON_TOP));
    }

    @Test
    void scrollingAndRestorationAreClampedAndSwitchingCategoryResetsTheList() {
        var home = home();
        var category = HandbookCategory.PLAYER_TRADE_POINTS;
        home.select(category);
        int maximum = PlayerShippingProfileEncyclopediaPage.maximumScroll(7);
        assertTrue(maximum > 0);
        for (int index = 0; index < 20; index++) home.scroll(-1);
        assertEquals(maximum, home.position().scroll());
        home.scroll(Double.NaN);
        home.scroll(Double.NEGATIVE_INFINITY);
        home.scroll(0);
        assertEquals(maximum, home.position().scroll());
        assertFalse(home.select(category));
        assertEquals(maximum, home.position().scroll());

        var refreshed = home();
        refreshed.restore(home.position());
        assertEquals(home.position(), refreshed.position());
        refreshed.scroll(1);
        assertEquals(0, refreshed.position().scroll());
        refreshed.restore(new PlayerShippingProfileEncyclopediaPage.Position(category.id(), Integer.MAX_VALUE));
        assertEquals(maximum, refreshed.position().scroll());
        refreshed.select(HandbookCategory.MAP_AND_NAVIGATION);
        assertEquals(0, refreshed.position().scroll());
        refreshed.restore(new PlayerShippingProfileEncyclopediaPage.Position("removed_category", 50));
        assertEquals("", refreshed.position().categoryId());
        assertEquals(0, refreshed.position().scroll());
        refreshed.restore(null);
        assertEquals("", refreshed.position().categoryId());
        assertEquals(0, PlayerShippingProfileEncyclopediaPage.maximumScroll(-1));
        assertEquals(0, PlayerShippingProfileEncyclopediaPage.maximumScroll(6));
        assertEquals(Integer.MAX_VALUE, PlayerShippingProfileEncyclopediaPage.maximumScroll(Integer.MAX_VALUE));
    }

    @Test
    void listHitTestingRespectsItsClipAndScrollOffset() {
        var home = home();
        home.select(HandbookCategory.PLAYER_TRADE_POINTS);
        assertEquals(0, home.topicAt(rightX(10), rightY(73), BOOK_LEFT, BOOK_TOP));
        assertEquals(1, home.topicAt(rightX(10), rightY(88), BOOK_LEFT, BOOK_TOP));
        assertEquals(-1, home.topicAt(rightX(10), rightY(85), BOOK_LEFT, BOOK_TOP));
        assertEquals(-1, home.topicAt(rightX(10), rightY(87.99), BOOK_LEFT, BOOK_TOP));
        assertEquals(-1, home.topicAt(rightX(10), rightY(72.99), BOOK_LEFT, BOOK_TOP));
        assertEquals(-1, home.topicAt(rightX(10), rightY(160), BOOK_LEFT, BOOK_TOP));
        assertEquals(0, home.topicAt(rightX(9), rightY(80), BOOK_LEFT, BOOK_TOP));
        assertEquals(-1, home.topicAt(rightX(8.99), rightY(80), BOOK_LEFT, BOOK_TOP));
        assertEquals(-1, home.topicAt(rightX(123), rightY(80), BOOK_LEFT, BOOK_TOP));
        home.scroll(-1);
        assertEquals(6, home.topicAt(rightX(10), rightY(159.99), BOOK_LEFT, BOOK_TOP));
        home.select(HandbookCategory.GETTING_STARTED);
        assertEquals(-1, home.topicAt(rightX(10), rightY(140), BOOK_LEFT, BOOK_TOP));
    }

    @Test
    void returningFromLinkedArticlesPreservesTheHomeCategoryAndScroll() {
        var home = home();
        home.select(HandbookCategory.PLAYER_TRADE_POINTS);
        home.scroll(-1);
        int scroll = home.position().scroll();
        var reading = new cn.or15.cargoverse.client.handbook.HandbookReadingState();
        reading.open(ResourceLocation.parse("test:player_trade_points/a6"));
        reading.open(ResourceLocation.parse("test:containers/a0"));
        home.reader().restore(reading.position());
        assertTrue(home.reader().isOpen());
        home.reader().home();
        assertFalse(home.reader().isOpen());
        assertEquals(HandbookCategory.PLAYER_TRADE_POINTS.id(), home.position().categoryId());
        assertEquals(scroll, home.position().scroll());
        assertNull(home.position().reader().current());
    }

    @Test
    void artworkUsesNativeDimensionsAndEveryTopicHasBothTranslations() throws IOException {
        var background = ImageIO.read(ASSETS.resolve(
            "textures/gui/player_shipping_profile/pages/encyclopedia_home.png").toFile());
        assertNotNull(background);
        assertEquals(295, background.getWidth());
        assertEquals(222, background.getHeight());
        var entryBackground = ImageIO.read(ASSETS.resolve(
            "textures/gui/player_shipping_profile/encyclopedia/entry_button.png").toFile());
        assertNotNull(entryBackground);
        assertEquals(114, entryBackground.getWidth());
        assertEquals(PlayerShippingProfileEncyclopediaPage.ENTRY_HEIGHT, entryBackground.getHeight());
        var ids = new HashSet<String>();
        for (HandbookCategory category : HandbookCategory.values()) {
            assertTrue(ids.add(category.id()));
            assertSame(category, HandbookCategory.byId(category.id()));
            var icon = ImageIO.read(ASSETS.resolve(category.icon().getPath()).toFile());
            assertNotNull(icon);
            assertEquals(38, icon.getWidth());
            assertEquals(category.iconHeight(), icon.getHeight());
        }
        assertNull(HandbookCategory.byId(null));
        for (String language : List.of("zh_cn", "en_us")) {
            var json = JsonParser.parseString(Files.readString(
                ASSETS.resolve("lang/" + language + ".json"))).getAsJsonObject();
            for (String key : List.of("title", "choose_category", "topics", "empty_category")) {
                assertTrue(json.has(HandbookCategory.LANGUAGE_PREFIX + key));
            }
            for (HandbookCategory category : HandbookCategory.values()) {
                assertFalse(json.get(category.titleKey()).getAsString().isBlank());
                assertFalse(json.get(category.summaryKey()).getAsString().isBlank());
            }
        }
    }

    private static HandbookCategory categoryAt(double x, double y) {
        return PlayerShippingProfileEncyclopediaPage.categoryAt(
            PlayerShippingProfileLayout.LEFT_PAGE.screenX(BOOK_LEFT, 0) + x,
            PlayerShippingProfileLayout.LEFT_PAGE.screenY(BOOK_TOP, 0) + y,
            BOOK_LEFT, BOOK_TOP);
    }

    private static PlayerShippingProfileEncyclopediaPage home() {
        var sources = new java.util.LinkedHashMap<ResourceLocation, String>();
        for (HandbookCategory category : HandbookCategory.values()) {
            for (int index = 0; index < (category == HandbookCategory.PLAYER_TRADE_POINTS ? 7 : 4); index++) {
                sources.put(ResourceLocation.parse("test:handbook/entries/zh_cn/" + category.id() + "/a" + index + ".md"),
                    "# Article " + index + "\nBody");
            }
        }
        var view = HandbookLibrary.load(sources).view("zh_cn");
        return new PlayerShippingProfileEncyclopediaPage(() -> view);
    }

    private static double rightX(double x) {
        return PlayerShippingProfileLayout.RIGHT_PAGE.screenX(BOOK_LEFT, 0) + x;
    }

    private static double rightY(double y) {
        return PlayerShippingProfileLayout.RIGHT_PAGE.screenY(BOOK_TOP, 0) + y;
    }
}
