package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Declares the chapters and sub-pages presented by the shipping profile.
 * Actual page backgrounds and renderers are added here without changing the
 * screen, navigation controls, or page-turn lifecycle.
 */
final class PlayerShippingProfileContentCatalog {
    static final int TRADE_MAP_CHAPTER_INDEX = 5;
    private static final ResourceLocation BLANK_BACKGROUND =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "textures/gui/player_shipping_profile/page_turn/blank_page.png");
    private static final PlayerShippingProfileContent.PageBackground
        BLANK_PAGE_BACKGROUND = background(BLANK_BACKGROUND,
            PlayerShippingProfileLayout.PAGE_BACKGROUND_X,
            PlayerShippingProfileLayout.PAGE_BACKGROUND_Y,
            PlayerShippingProfileLayout.PAGE_BACKGROUND_WIDTH,
            PlayerShippingProfileLayout.PAGE_BACKGROUND_HEIGHT);
    private static final PlayerShippingProfileContent.PageBackground
        PROFILE_OVERVIEW_BACKGROUND = background(
            texture("pages/profile_overview"), 27, 12, 295, 222);
    private static final PlayerShippingProfileContent.PageBackground
        CARGO_CONTAINER_INDEX_BACKGROUND = background(
            texture("pages/cargo_container_index"), 27, 7, 295, 227);
    private static final PlayerShippingProfileContent.PageBackground
        CARGO_CONTAINER_ARCHIVE_BACKGROUND = background(
            texture("pages/cargo_container_archive"), 27, 7, 295, 227);
    private static final PlayerShippingProfileContent.PageBackground
        MANUFACTURER_REPUTATION_BACKGROUND = background(
            texture("pages/manufacturer_reputation"), 27, 12, 295, 222);
    private static final PlayerShippingProfileContent.PageBackground
        STATISTICS_BACKGROUND = background(
            texture("pages/statistics"), 27, 12, 295, 222);
    private static final PlayerShippingProfileContent.PageBackground
        TRADE_MAP_BACKGROUND = background(
            texture("pages/trade_map"), 27, 12, 295, 222);
    private static final PlayerShippingProfileContent.PageRenderer
        EMPTY_PAGE = (canvas, profile) -> {};

    private PlayerShippingProfileContentCatalog() {
    }

    static PlayerShippingProfileContent create(
        PlayerShippingProfileViewData profile) {
        return new PlayerShippingProfileContent(List.of(
            overviewChapter(),
            cargoContainerChapter(profile),
            manufacturerReputationChapter(profile),
            statisticsChapter(),
            reservedChapter("chapter_5"),
            chapter("trade_map", List.of(
                new PlayerShippingProfileContent.SubPage(
                    TRADE_MAP_BACKGROUND,
                    PlayerShippingProfileRoutesPage::render,
                    PlayerShippingProfileDestinationPage::render)))
        ));
    }

    private static PlayerShippingProfileContent.Chapter overviewChapter() {
        return chapter("chapter_1", List.of(
            new PlayerShippingProfileContent.SubPage(
                PROFILE_OVERVIEW_BACKGROUND,
                PlayerShippingProfileOverviewPage::renderLeft,
                PlayerShippingProfileOverviewPage::renderRight)));
    }

    private static PlayerShippingProfileContent.Chapter cargoContainerChapter(
        PlayerShippingProfileViewData profile) {
        List<PlayerShippingProfileContent.SubPage> pages = new ArrayList<>();
        pages.add(new PlayerShippingProfileContent.SubPage(
            CARGO_CONTAINER_INDEX_BACKGROUND,
            PlayerShippingProfileCargoDirectoryPage::render,
            PlayerShippingProfileCargoArchivePage::renderStarter));
        for (int containerIndex = 0;
             containerIndex < profile.cargoContainers().size();
             containerIndex += 2) {
            pages.add(cargoContainerArchiveSubPage(containerIndex));
        }
        return chapter("chapter_2", pages);
    }

    /** One spread can present two containers; append more as the owned list grows. */
    private static PlayerShippingProfileContent.SubPage
        cargoContainerArchiveSubPage(int firstContainerIndex) {
        return new PlayerShippingProfileContent.SubPage(
            CARGO_CONTAINER_ARCHIVE_BACKGROUND,
            (canvas, profile) ->
                PlayerShippingProfileCargoArchivePage.render(
                    canvas, profile, firstContainerIndex),
            (canvas, profile) ->
                PlayerShippingProfileCargoArchivePage.render(
                    canvas, profile, firstContainerIndex + 1));
    }

    private static PlayerShippingProfileContent.Chapter
        manufacturerReputationChapter(PlayerShippingProfileViewData profile) {
        int spreadCount = Math.max(1,
            (profile.manufacturers().size() + 1) / 2);
        List<PlayerShippingProfileContent.SubPage> pages = new ArrayList<>(
            spreadCount);
        for (int spread = 0; spread < spreadCount; spread++) {
            int firstManufacturer = spread * 2;
            pages.add(new PlayerShippingProfileContent.SubPage(
                MANUFACTURER_REPUTATION_BACKGROUND,
                (canvas, data) -> PlayerShippingProfileManufacturerPage.render(
                    canvas, data, firstManufacturer),
                (canvas, data) -> PlayerShippingProfileManufacturerPage.render(
                    canvas, data, firstManufacturer + 1)));
        }
        return chapter("chapter_3", pages);
    }

    private static PlayerShippingProfileContent.Chapter statisticsChapter() {
        return chapter("chapter_4", List.of(
            new PlayerShippingProfileContent.SubPage(
                STATISTICS_BACKGROUND,
                PlayerShippingProfileStatisticsPage::renderLeft,
                PlayerShippingProfileStatisticsPage::renderRight)));
    }

    /** Keeps two navigable spreads ready for each chapter under construction. */
    private static PlayerShippingProfileContent.Chapter reservedChapter(
        String id) {
        return chapter(id, List.of(blankSubPage(), blankSubPage()));
    }

    private static PlayerShippingProfileContent.Chapter chapter(
        String id, List<PlayerShippingProfileContent.SubPage> subPages) {
        return new PlayerShippingProfileContent.Chapter(id, subPages);
    }

    private static PlayerShippingProfileContent.SubPage blankSubPage() {
        return new PlayerShippingProfileContent.SubPage(
            BLANK_PAGE_BACKGROUND, EMPTY_PAGE, EMPTY_PAGE);
    }

    private static PlayerShippingProfileContent.PageBackground background(
        ResourceLocation texture, int x, int y, int width, int height) {
        return new PlayerShippingProfileContent.PageBackground(
            texture, x, y, width, height);
    }

    private static ResourceLocation texture(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "textures/gui/player_shipping_profile/" + path + ".png");
    }
}
