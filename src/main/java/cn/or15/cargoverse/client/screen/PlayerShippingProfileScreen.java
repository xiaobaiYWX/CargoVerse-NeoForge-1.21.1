package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/**
 * Top-level lifecycle coordinator for the player shipping profile book.
 */
public final class PlayerShippingProfileScreen extends Screen {
    public static final int BACKGROUND_WIDTH =
        PlayerShippingProfileLayout.BOOK_WIDTH;
    public static final int BACKGROUND_HEIGHT =
        PlayerShippingProfileLayout.BOOK_HEIGHT;
    private static final ResourceLocation BACKGROUND =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "textures/gui/player_shipping_profile/base.png");

    private final PlayerShippingProfileContent content;
    private final PlayerShippingProfileViewData profile;
    private final PlayerShippingProfileNavigationState navigation;
    private final PlayerShippingProfileNavigationControls controls =
        new PlayerShippingProfileNavigationControls();
    private final PlayerShippingProfilePageTurnAnimation pageTurn =
        new PlayerShippingProfilePageTurnAnimation();

    public PlayerShippingProfileScreen(PlayerShippingProfileViewData profile) {
        this(PlayerShippingProfileContentCatalog.create(), profile);
    }

    PlayerShippingProfileScreen(PlayerShippingProfileContent content,
                                PlayerShippingProfileViewData profile) {
        super(Component.translatable(
            "screen.cargoverse.player_shipping_profile.title"));
        this.content = Objects.requireNonNull(content, "content");
        this.profile = Objects.requireNonNull(profile, "profile");
        this.navigation = new PlayerShippingProfileNavigationState(content);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY,
                       float partialTick) {
        renderScreenBackground(graphics, partialTick);

        int bookLeft = (width - BACKGROUND_WIDTH) / 2;
        int bookTop = (height - BACKGROUND_HEIGHT) / 2;
        long nowMillis = Util.getMillis();
        completePageTurn(nowMillis);
        drawBook(graphics, bookLeft, bookTop);

        if (pageTurn.isActive()) {
            pageTurn.render(graphics, bookLeft, bookTop, nowMillis);
        } else {
            content.render(graphics, font, bookLeft, bookTop,
                navigation.chapterIndex(), navigation.subPageIndex(), profile);
        }

        controls.render(graphics, bookLeft, bookTop, mouseX, mouseY,
            navigation.chapterCount(), navigation.chapterIndex(),
            !pageTurn.isActive() && navigation.hasPreviousSubPage(),
            !pageTurn.isActive() && navigation.hasNextSubPage());
        graphics.flush();
    }

    private void renderScreenBackground(GuiGraphics graphics,
                                        float partialTick) {
        renderBlurredBackground(partialTick);
        graphics.flush();
        renderTransparentBackground(graphics);
        graphics.flush();
    }

    private static void drawBook(GuiGraphics graphics, int bookLeft,
                                 int bookTop) {
        graphics.blit(BACKGROUND, bookLeft, bookTop, BACKGROUND_WIDTH,
            BACKGROUND_HEIGHT, 0.0F, 0.0F, BACKGROUND_WIDTH,
            BACKGROUND_HEIGHT, BACKGROUND_WIDTH, BACKGROUND_HEIGHT);
    }

    private void completePageTurn(long nowMillis) {
        if (!pageTurn.isComplete(nowMillis)) {
            return;
        }
        navigation.commit(new PlayerShippingProfileNavigationState.Target(
            pageTurn.targetChapter(), pageTurn.targetSubPage()));
        pageTurn.finish();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (pageTurn.isActive()) {
            return true;
        }

        int bookLeft = (width - BACKGROUND_WIDTH) / 2;
        int bookTop = (height - BACKGROUND_HEIGHT) / 2;
        int chapter = controls.chapterAt(mouseX, mouseY, bookLeft, bookTop,
            navigation.chapterCount(), navigation.chapterIndex());
        if (chapter >= 0) {
            requestPageTurn(navigation.chapterStart(chapter));
            return true;
        }
        if (navigation.hasPreviousSubPage()
            && controls.isPreviousArrowAt(mouseX, mouseY,
                bookLeft, bookTop)) {
            requestPageTurn(navigation.previousSubPage());
            return true;
        }
        if (navigation.hasNextSubPage()
            && controls.isNextArrowAt(mouseX, mouseY, bookLeft, bookTop)) {
            requestPageTurn(navigation.nextSubPage());
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void requestPageTurn(
        PlayerShippingProfileNavigationState.Target target) {
        if (navigation.isCurrent(target)) {
            return;
        }
        pageTurn.start(target.chapterIndex(), target.subPageIndex(),
            navigation.isForward(target), Util.getMillis());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
