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
    private static final String LANG = "screen.cargoverse.player_shipping_profile.";
    private static final PlayerShippingProfileContent.PageBackground
        ENCYCLOPEDIA_BACKGROUND = background(
            texture("pages/encyclopedia_home"), 27, 12, 295, 222);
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

    private PlayerShippingProfileContentCatalog() {
    }

    static PlayerShippingProfileContent create(
        PlayerShippingProfileViewData profile) {
        return create(profile, new PlayerShippingProfileEncyclopediaPage());
    }

    static PlayerShippingProfileContent create(
        PlayerShippingProfileViewData profile,
        PlayerShippingProfileEncyclopediaPage encyclopedia) {
        return new PlayerShippingProfileContent(List.of(
            overviewChapter(),
            cargoContainerChapter(profile),
            manufacturerReputationChapter(profile),
            statisticsChapter(),
            chapter("encyclopedia", LANG + "encyclopedia.title", List.of(
                new PlayerShippingProfileContent.SubPage(
                    ENCYCLOPEDIA_BACKGROUND, encyclopedia::renderLeft,
                    encyclopedia::renderRight))),
            chapter("trade_map", "screen.cargoverse.trade_map.title", List.of(
                new PlayerShippingProfileContent.SubPage(
                    TRADE_MAP_BACKGROUND,
                    PlayerShippingProfileRecentTradesPage::render,
                    PlayerShippingProfileDestinationPage::render)))
        ));
    }

    private static PlayerShippingProfileContent.Chapter overviewChapter() {
        return chapter("chapter_1", LANG + "overview.profile", List.of(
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
        return chapter("chapter_2", LANG + "cargo_containers.index", pages);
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
        return chapter("chapter_3", LANG + "manufacturer.title", pages);
    }

    private static PlayerShippingProfileContent.Chapter statisticsChapter() {
        return chapter("chapter_4", LANG + "statistics.title", List.of(
            new PlayerShippingProfileContent.SubPage(
                STATISTICS_BACKGROUND,
                PlayerShippingProfileStatisticsPage::renderLeft,
                PlayerShippingProfileStatisticsPage::renderRight)));
    }

    private static PlayerShippingProfileContent.Chapter chapter(
        String id, String titleKey, List<PlayerShippingProfileContent.SubPage> subPages) {
        return new PlayerShippingProfileContent.Chapter(id, titleKey, subPages);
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
