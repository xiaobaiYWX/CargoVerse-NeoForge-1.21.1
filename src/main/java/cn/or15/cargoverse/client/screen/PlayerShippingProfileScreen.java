package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.client.trademap.TradeMapClient;
import cn.or15.cargoverse.client.trademap.TradeMapView;
import cn.or15.cargoverse.network.DeletePlayerShippingProfileCargoPacket;
import cn.or15.cargoverse.player.PlayerShippingProfileCargoContainerData;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.Objects;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Top-level lifecycle coordinator for the player shipping profile book.
 */
public final class PlayerShippingProfileScreen extends Screen
    implements cn.or15.cargoverse.client.trademap.TradeMapViewHost {
    private static final Map<UUID, ReadingPosition> READING_POSITIONS =
        new HashMap<>();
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
    private PlayerShippingProfilePageTurnAnimation pageTurn =
        new PlayerShippingProfilePageTurnAnimation();
    private PlayerShippingProfileMapFoldAnimation mapFold =
        new PlayerShippingProfileMapFoldAnimation();
    private PlayerShippingProfileNavigationState.Target afterMapFold;
    private TradeMapView tradeMap;
    private int cargoDirectoryScroll;
    private PlayerShippingProfileCargoContainerData pendingDelete;
    private final Set<Integer> heldCloseKeys = new HashSet<>();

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
        ReadingPosition remembered = READING_POSITIONS.get(profile.playerId());
        if (remembered != null) {
            int chapter = Math.min(remembered.chapter(), content.chapterCount() - 1);
            int page = Math.min(remembered.page(), content.subPageCount(chapter) - 1);
            navigation.commit(new PlayerShippingProfileNavigationState.Target(
                chapter, page));
            cargoDirectoryScroll = Math.min(remembered.scroll(),
                PlayerShippingProfileCargoDirectoryPage.maximumScroll(profile));
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY,
                       float partialTick) {
        renderScreenBackground(graphics, partialTick);

        int bookLeft = (width - BACKGROUND_WIDTH) / 2;
        int bookTop = (height - BACKGROUND_HEIGHT) / 2;
        long nowMillis = Util.getMillis();
        mapFold.update(nowMillis);
        if (afterMapFold != null && mapFold.isFolded()) {
            var target = afterMapFold;
            afterMapFold = null;
            requestPageTurn(target);
        }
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
                && !mapFold.isAnimating()
                && navigation.hasPreviousSubPage(),
            pendingDelete == null && !pageTurn.isActive()
                && !mapFold.isAnimating()
                && navigation.hasNextSubPage());
        if (isMapChapter() && !pageTurn.isActive()) {
            mapFold.render(graphics, bookLeft, bookTop, mouseX, mouseY,
                nowMillis);
            if (mapFold.isExpanded()) {
                prepareTradeMap(bookLeft, bookTop);
                tradeMap.render(graphics, font, mouseX, mouseY);
                // The ragged paper rim hides the rectangular canvas edges.
                mapFold.renderBorder(graphics, bookLeft, bookTop);
            }
            if (mapFold.isFolded()) {
                PlayerShippingProfileRoutesPage.renderTooltip(graphics, font,
                    bookLeft, bookTop, mouseX, mouseY, profile);
                PlayerShippingProfileDestinationPage.renderTooltip(graphics, font,
                    bookLeft, bookTop, mouseX, mouseY);
            }
        }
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
        if (pageTurn.isActive() || mapFold.isAnimating()) {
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
        if (isMapChapter() && mapFold.isFolded()
            && (destinationAction(mouseX, mouseY, bookLeft, bookTop)
                || showRouteOnMap(mouseX, mouseY, bookLeft, bookTop))) return true;
        if (isTradeMapExpanded()) {
            prepareTradeMap(bookLeft, bookTop);
            if (tradeMap.mouseClicked(mouseX, mouseY, button)) return true;
        }
        if (isMapChapter()
            && mapFold.isMapAt(mouseX, mouseY, bookLeft, bookTop)) {
            if (mapFold.isFolded()) {
                mapFold.unfold(Util.getMillis());
            } else {
                mapFold.fold(Util.getMillis());
            }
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

    private boolean showRouteOnMap(double mouseX, double mouseY,
                                    int bookLeft, int bookTop) {
        var routes = TradeMapClient.potentialRoutes(profile.cargoUnits());
        int index = PlayerShippingProfileRoutesPage.showOnMapIndexAt(
            mouseX, mouseY, bookLeft, bookTop, routes.size());
        if (index < 0) return false;
        var route = routes.get(index);
        if (route.demandKnown()) {
            prepareTradeMap(bookLeft, bookTop);
            if (tradeMap.focusTradePoint(route.destinationId())) {
                mapFold.unfold(Util.getMillis());
                minecraft.getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            }
        }
        return true;
    }

    private boolean destinationAction(double mouseX, double mouseY, int bookLeft, int bookTop) {
        var action = PlayerShippingProfileDestinationPage.actionAt(mouseX, mouseY, bookLeft, bookTop);
        if (action == PlayerShippingProfileDestinationPage.Action.NONE) return false;
        if (TradeMapClient.navigationDestination() == null) return true;
        if (action == PlayerShippingProfileDestinationPage.Action.CLEAR) {
            TradeMapClient.clearNavigation();
        } else {
            prepareTradeMap(bookLeft, bookTop);
            if (!tradeMap.focusNavigationDestination()) return true;
            mapFold.unfold(Util.getMillis());
        }
        minecraft.getSoundManager().play(
            SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX,
                                 double scrollY) {
        if (pendingDelete != null) return true;
        if (mapFold.isAnimating()) return true;
        if (isTradeMapExpanded()) {
            prepareTradeMap((width - BACKGROUND_WIDTH) / 2,
                (height - BACKGROUND_HEIGHT) / 2);
            return tradeMap.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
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
        if (isCloseKey(keyCode, scanCode)) {
            // A held key must not close the book when folding finishes.
            if (!heldCloseKeys.add(keyCode)) return true;
            if (pendingDelete != null) {
                pendingDelete = null;
                return true;
            }
            mapFold.update(Util.getMillis());
            if (isMapChapter() && !mapFold.isFolded()) {
                afterMapFold = null;
                if (tradeMap != null) tradeMap.stopDragging();
                mapFold.fold(Util.getMillis());
                return true;
            }
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private boolean isCloseKey(int keyCode, int scanCode) {
        return keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_E
            || minecraft != null
                && minecraft.options.keyInventory.matches(keyCode, scanCode);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        heldCloseKeys.remove(keyCode);
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        int chapter = pageTurn.isActive()
            ? pageTurn.targetChapter() : navigation.chapterIndex();
        int page = pageTurn.isActive()
            ? pageTurn.targetSubPage() : navigation.subPageIndex();
        READING_POSITIONS.put(profile.playerId(),
            new ReadingPosition(chapter, page, cargoDirectoryScroll));
        if (tradeMap != null) tradeMap.stopDragging();
        super.removed();
    }

    private record ReadingPosition(int chapter, int page, int scroll) {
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
        // Server profile updates must not skip a pending fold-before-turn.
        refreshed.pageTurn = pageTurn;
        refreshed.mapFold = mapFold;
        refreshed.afterMapFold = afterMapFold;
        refreshed.tradeMap = tradeMap;
        refreshed.heldCloseKeys.addAll(heldCloseKeys);
        return refreshed;
    }

    private void requestPageTurn(
        PlayerShippingProfileNavigationState.Target target) {
        if (navigation.isCurrent(target)) {
            return;
        }
        if (isMapChapter() && !mapFold.isFolded()) {
            afterMapFold = target;
            mapFold.fold(Util.getMillis());
            return;
        }
        pageTurn.start(target.chapterIndex(), target.subPageIndex(),
            navigation.isForward(target), Util.getMillis());
    }

    private boolean isMapChapter() {
        return navigation.chapterIndex()
            == PlayerShippingProfileContentCatalog.TRADE_MAP_CHAPTER_INDEX;
    }

    public boolean isTradeMapExpanded() {
        return isMapChapter() && !pageTurn.isActive() && mapFold.isExpanded();
    }

    private void prepareTradeMap(int bookLeft, int bookTop) {
        if (tradeMap == null) tradeMap = TradeMapClient.createView();
        tradeMap.setBounds(
            PlayerShippingProfileMapFoldAnimation.expandedLeft(bookLeft) + 12,
            PlayerShippingProfileMapFoldAnimation.expandedTop(bookTop) + 12,
            PlayerShippingProfileMapFoldAnimation.expandedWidth() - 24,
            PlayerShippingProfileMapFoldAnimation.expandedHeight() - 20);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button,
                                double dragX, double dragY) {
        if (isTradeMapExpanded()) {
            prepareTradeMap((width - BACKGROUND_WIDTH) / 2,
                (height - BACKGROUND_HEIGHT) / 2);
            return tradeMap.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (tradeMap != null) tradeMap.stopDragging();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
