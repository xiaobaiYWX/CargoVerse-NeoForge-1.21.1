package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Declares the chapters and sub-pages presented by the shipping profile.
 * Actual page backgrounds and renderers are added here without changing the
 * screen, navigation controls, or page-turn lifecycle.
 */
final class PlayerShippingProfileContentCatalog {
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
    private static final PlayerShippingProfileContent.PageRenderer
        EMPTY_PAGE = (canvas, profile) -> {};

    private PlayerShippingProfileContentCatalog() {
    }

    static PlayerShippingProfileContent create() {
        return new PlayerShippingProfileContent(List.of(
            overviewChapter(),
            reservedChapter("chapter_2"),
            reservedChapter("chapter_3"),
            reservedChapter("chapter_4"),
            reservedChapter("chapter_5")
        ));
    }

    private static PlayerShippingProfileContent.Chapter overviewChapter() {
        return chapter("chapter_1", List.of(
            new PlayerShippingProfileContent.SubPage(
                PROFILE_OVERVIEW_BACKGROUND,
                PlayerShippingProfileOverviewPage::renderLeft,
                PlayerShippingProfileOverviewPage::renderRight)));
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
