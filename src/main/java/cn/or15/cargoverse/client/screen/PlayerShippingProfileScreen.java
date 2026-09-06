package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.network.DeletePlayerShippingProfileCargoPacket;
import cn.or15.cargoverse.player.PlayerShippingProfileCargoContainerData;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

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
    private int cargoDirectoryScroll;
    private PlayerShippingProfileCargoContainerData pendingDelete;

    public PlayerShippingProfileScreen(PlayerShippingProfileViewData profile) {
        this(PlayerShippingProfileContentCatalog.create(profile), profile);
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
                navigation.chapterIndex(), navigation.subPageIndex(), profile,
                mouseX, mouseY, cargoDirectoryScroll);
        }

        controls.render(graphics, bookLeft, bookTop, mouseX, mouseY,
            navigation.chapterCount(), navigation.chapterIndex(),
            pendingDelete == null && !pageTurn.isActive()
                && navigation.hasPreviousSubPage(),
            pendingDelete == null && !pageTurn.isActive()
                && navigation.hasNextSubPage());
        if (pendingDelete != null) {
            PlayerShippingProfileDeleteDialog.render(graphics, font, width,
                height, mouseX, mouseY,
                Component.literal(pendingDelete.displayName()));
        }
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
        if (pendingDelete != null) {
            if (button == 0) {
                PlayerShippingProfileDeleteDialog.Action action =
                    PlayerShippingProfileDeleteDialog.actionAt(mouseX,
                        mouseY, width, height);
                if (action == PlayerShippingProfileDeleteDialog.Action.CONFIRM) {
                    long containerId = pendingDelete.containerId();
                    pendingDelete = null;
                    PacketDistributor.sendToServer(
                        new DeletePlayerShippingProfileCargoPacket(
                            containerId));
                } else if (action
                    == PlayerShippingProfileDeleteDialog.Action.CANCEL) {
                    pendingDelete = null;
                }
            }
            return true;
        }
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
        if (navigation.chapterIndex()
            == PlayerShippingProfileCargoDirectoryPage.CHAPTER_INDEX
            && navigation.subPageIndex() == 0) {
            if (profile.starterContainer() != null
                && PlayerShippingProfileCargoArchivePage.isDeleteButtonAt(mouseX, mouseY,
                    bookLeft, bookTop, PlayerShippingProfileLayout.RIGHT_PAGE)) {
                openDeleteConfirmation(profile.starterContainer());
                return true;
            }
            int containerIndex =
                PlayerShippingProfileCargoDirectoryPage.containerAt(
                    mouseX, mouseY, bookLeft, bookTop, profile,
                    cargoDirectoryScroll);
            if (containerIndex >= 0) {
                requestPageTurn(new PlayerShippingProfileNavigationState.Target(
                    PlayerShippingProfileCargoDirectoryPage.CHAPTER_INDEX,
                    PlayerShippingProfileCargoDirectoryPage
                        .subPageForContainer(containerIndex)));
                return true;
            }
        }
        if (navigation.chapterIndex()
            == PlayerShippingProfileCargoDirectoryPage.CHAPTER_INDEX
            && navigation.subPageIndex() > 0) {
            int containerIndex =
                PlayerShippingProfileCargoArchivePage.deleteContainerAt(
                    mouseX, mouseY, bookLeft, bookTop, profile,
                    navigation.subPageIndex());
            if (containerIndex >= 0) {
                openDeleteConfirmation(
                    profile.cargoContainers().get(containerIndex));
                return true;
            }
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

    private void openDeleteConfirmation(
        PlayerShippingProfileCargoContainerData container) {
        pendingDelete = container;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX,
                                 double scrollY) {
        if (pendingDelete != null) return true;
        if (pageTurn.isActive() || navigation.chapterIndex()
            != PlayerShippingProfileCargoDirectoryPage.CHAPTER_INDEX
            || navigation.subPageIndex() != 0) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        int bookLeft = (width - BACKGROUND_WIDTH) / 2;
        int bookTop = (height - BACKGROUND_HEIGHT) / 2;
        if (!PlayerShippingProfileCargoDirectoryPage.isViewportAt(
            mouseX, mouseY, bookLeft, bookTop)) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        int maximum =
            PlayerShippingProfileCargoDirectoryPage.maximumScroll(
                profile);
        if (scrollY > 0.0D) {
            cargoDirectoryScroll = Math.max(0,
                cargoDirectoryScroll - 12);
        } else if (scrollY < 0.0D) {
            cargoDirectoryScroll = Math.min(maximum,
                cargoDirectoryScroll + 12);
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (pendingDelete != null && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            pendingDelete = null;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    public PlayerShippingProfileScreen refreshed(
        PlayerShippingProfileViewData refreshedProfile) {
        PlayerShippingProfileScreen refreshed =
            new PlayerShippingProfileScreen(refreshedProfile);
        int chapter = Math.min(navigation.chapterIndex(),
            refreshed.content.chapterCount() - 1);
        int subPage = Math.min(navigation.subPageIndex(),
            refreshed.content.subPageCount(chapter) - 1);
        refreshed.navigation.commit(
            new PlayerShippingProfileNavigationState.Target(chapter,
                Math.max(0, subPage)));
        refreshed.cargoDirectoryScroll = Math.min(cargoDirectoryScroll,
            PlayerShippingProfileCargoDirectoryPage.maximumScroll(
                refreshedProfile));
        return refreshed;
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
