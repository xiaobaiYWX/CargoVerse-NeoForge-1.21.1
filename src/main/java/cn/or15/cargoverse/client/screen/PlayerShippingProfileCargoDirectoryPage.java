package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.player.PlayerShippingProfileCargoContainerData;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Scrollable, size-class-grouped directory for chapter two. */
final class PlayerShippingProfileCargoDirectoryPage {
    static final int CHAPTER_INDEX = 1;
    private static final String LANG =
        "screen.cargoverse.player_shipping_profile.cargo_containers.";
    private static final int HEADING_COLOR = 0xFF70451F;
    private static final List<String> LEVELS =
        List.of("S", "M", "L", "X", "XL");
    private static final float GROUP_SCALE = 0.55F;
    private static final float ENTRY_SCALE = 0.42F;
    private static final int CONTENT_TOP = 22;
    private static final int ENTRY_X = 10;
    private static final int ENTRY_RIGHT = 121;
    private static final int ROW_HEIGHT = 6;
    private static final int VIEW_TOP = 20;
    private static final int VIEW_BOTTOM = 198;
    private static final int HOVER_COLOR = 0xFF9A5530;
    private static final int LEADER_COLOR = 0x9970451F;
    private static final int SCROLL_TRACK_COLOR = 0x4070451F;
    private static final int SCROLL_THUMB_COLOR = 0xA070451F;

    private PlayerShippingProfileCargoDirectoryPage() {
    }

    static void render(
        PlayerShippingProfileContent.PageCanvas canvas,
        PlayerShippingProfileViewData profile) {
        canvas.drawCentered(Component.translatable(LANG + "index"), 8,
            HEADING_COLOR);
        int scrollOffset = Math.min(canvas.scrollOffset(),
            maximumScroll(profile));
        canvas.graphics().enableScissor(canvas.screenX(8),
            canvas.screenY(VIEW_TOP), canvas.screenX(124),
            canvas.screenY(VIEW_BOTTOM));
        try {
            for (DirectoryGroup group : groups(profile)) {
                int headingY = group.headingY() - scrollOffset;
                canvas.drawScaled(Component.translatable(LANG + "size_group",
                        group.sizeClass()), ENTRY_X, headingY,
                    GROUP_SCALE, HEADING_COLOR);
                for (DirectoryEntry entry : group.entries()) {
                    renderEntry(canvas, profile, entry,
                        entry.y() - scrollOffset);
                }
            }
        } finally {
            canvas.graphics().disableScissor();
        }
        renderScrollbar(canvas, profile, scrollOffset);
    }

    static int containerAt(double mouseX, double mouseY, int bookLeft,
                           int bookTop,
                           PlayerShippingProfileViewData profile,
                           int scrollOffset) {
        int originX = PlayerShippingProfileLayout.LEFT_PAGE.screenX(bookLeft,
            0);
        int originY = PlayerShippingProfileLayout.LEFT_PAGE.screenY(bookTop,
            0);
        if (!isViewportAt(mouseX, mouseY, bookLeft, bookTop)) return -1;
        int safeScrollOffset = Math.min(Math.max(0, scrollOffset),
            maximumScroll(profile));
        for (DirectoryGroup group : groups(profile)) {
            for (DirectoryEntry entry : group.entries()) {
                int renderedY = entry.y() - safeScrollOffset;
                if (mouseX >= originX + 8 && mouseX < originX + 124
                    && mouseY >= originY + renderedY - 1
                    && mouseY < originY + renderedY + 5) {
                    return entry.containerIndex();
                }
            }
        }
        return -1;
    }

    static boolean isViewportAt(double mouseX, double mouseY, int bookLeft,
                                int bookTop) {
        int originX = PlayerShippingProfileLayout.LEFT_PAGE.screenX(bookLeft,
            0);
        int originY = PlayerShippingProfileLayout.LEFT_PAGE.screenY(bookTop,
            0);
        return mouseX >= originX + 8 && mouseX < originX + 124
            && mouseY >= originY + VIEW_TOP
            && mouseY < originY + VIEW_BOTTOM;
    }

    static int maximumScroll(PlayerShippingProfileViewData profile) {
        return Math.max(0, contentBottom(groups(profile)) - VIEW_BOTTOM);
    }

    static int subPageForContainer(int containerIndex) {
        return 1 + Math.max(0, containerIndex) / 2;
    }

    private static void renderEntry(
        PlayerShippingProfileContent.PageCanvas canvas,
        PlayerShippingProfileViewData profile, DirectoryEntry entry,
        int renderedY) {
        if (renderedY + ROW_HEIGHT <= VIEW_TOP
            || renderedY >= VIEW_BOTTOM) return;
        if (canvas.isMouseOver(8, renderedY - 1, 116, ROW_HEIGHT)) {
            canvas.graphics().renderOutline(canvas.screenX(8),
                canvas.screenY(renderedY - 1), 116, ROW_HEIGHT, HOVER_COLOR);
        }

        PlayerShippingProfileCargoContainerData container =
            profile.cargoContainers().get(entry.containerIndex());
        String pageNumber = String.format(Locale.ROOT, "%02d",
            entry.containerIndex() + 3);
        int pageWidth = Math.round(canvas.font().width(pageNumber)
            * ENTRY_SCALE);
        int pageX = ENTRY_RIGHT - pageWidth;
        String displayName = fitName(canvas, container.displayName(),
            pageX - ENTRY_X - 5);
        canvas.drawScaled(Component.literal(displayName), ENTRY_X,
            renderedY, ENTRY_SCALE, HEADING_COLOR);
        canvas.drawScaled(Component.literal(pageNumber), pageX, renderedY,
            ENTRY_SCALE, HEADING_COLOR);

        int nameWidth = Math.round(canvas.font().width(displayName)
            * ENTRY_SCALE);
        int leaderStart = ENTRY_X + nameWidth + 2;
        int leaderEnd = pageX - 2;
        int leaderY = renderedY + 3;
        for (int x = leaderStart; x < leaderEnd; x += 2) {
            canvas.graphics().fill(canvas.screenX(x), canvas.screenY(leaderY),
                canvas.screenX(x + 1), canvas.screenY(leaderY + 1),
                LEADER_COLOR);
        }
    }

    private static void renderScrollbar(
        PlayerShippingProfileContent.PageCanvas canvas,
        PlayerShippingProfileViewData profile, int scrollOffset) {
        int maximum = maximumScroll(profile);
        if (maximum <= 0) return;
        int viewHeight = VIEW_BOTTOM - VIEW_TOP;
        int contentHeight = viewHeight + maximum;
        int thumbHeight = Math.max(12,
            Math.round(viewHeight * (viewHeight / (float) contentHeight)));
        int thumbTravel = viewHeight - thumbHeight;
        int thumbY = VIEW_TOP + Math.round(thumbTravel
            * (scrollOffset / (float) maximum));
        canvas.graphics().fill(canvas.screenX(126), canvas.screenY(VIEW_TOP),
            canvas.screenX(127), canvas.screenY(VIEW_BOTTOM),
            SCROLL_TRACK_COLOR);
        canvas.graphics().fill(canvas.screenX(125), canvas.screenY(thumbY),
            canvas.screenX(128), canvas.screenY(thumbY + thumbHeight),
            SCROLL_THUMB_COLOR);
    }

    private static String fitName(
        PlayerShippingProfileContent.PageCanvas canvas, String value,
        int availableWidth) {
        String safe = value == null ? "" : value;
        int nativeWidth = Math.max(1, (int) Math.floor(availableWidth
            / ENTRY_SCALE));
        if (canvas.font().width(safe) <= nativeWidth) return safe;
        String suffix = "…";
        int contentWidth = Math.max(1, nativeWidth
            - canvas.font().width(suffix));
        return canvas.font().plainSubstrByWidth(safe, contentWidth) + suffix;
    }

    private static List<DirectoryGroup> groups(
        PlayerShippingProfileViewData profile) {
        List<DirectoryGroup> groups = new ArrayList<>(LEVELS.size());
        int headingY = CONTENT_TOP;
        for (String sizeClass : LEVELS) {
            List<DirectoryEntry> entries = new ArrayList<>();
            int entryY = headingY + 8;
            for (int index = 0; index < profile.cargoContainers().size();
                 index++) {
                if (!sizeClass.equals(
                    profile.cargoContainers().get(index).sizeClass())) {
                    continue;
                }
                entries.add(new DirectoryEntry(index, entryY));
                entryY += ROW_HEIGHT;
            }
            groups.add(new DirectoryGroup(sizeClass, headingY,
                List.copyOf(entries)));
            headingY = entryY + 4;
        }
        return List.copyOf(groups);
    }

    private static int contentBottom(List<DirectoryGroup> groups) {
        int bottom = VIEW_TOP;
        for (DirectoryGroup group : groups) {
            bottom = Math.max(bottom, group.headingY() + 6);
            for (DirectoryEntry entry : group.entries()) {
                bottom = Math.max(bottom, entry.y() + ROW_HEIGHT);
            }
        }
        return bottom;
    }

    private record DirectoryGroup(String sizeClass, int headingY,
                                  List<DirectoryEntry> entries) {
    }

    private record DirectoryEntry(int containerIndex, int y) {
    }
}
