package cn.or15.cargoverse.client.screen;

/** Native 240 x 237 atlas coordinates; labels stretch only their single-pixel middle strip. */
public final class PlayerTradeCoreLayout {
    public static final int WIDTH = 240, PANEL_HEIGHT = 206, HEIGHT = 237;
    public static final int MANAGER_TEXT_COLOR = 0xCDBCA8;
    public static final int NAME_TEXT_Y = 5, OWNER_TEXT_Y = 25, PLAYER_TEXT_Y = 173;
    public static final int HOLD_MASK_COLOR = 0x6655CC33;
    public static int holdMaskHeight(float progress) { return Math.round(TAB_H * Math.clamp(progress, 0, 1)); }
    public static final int LIST_X = 27, LIST_Y = 45, LIST_W = 180, ROW_H = 20, VISIBLE_ROWS = 6;
    public static final int SCROLL_X = 216, SCROLL_Y = 45, SCROLL_H = 120, SCROLL_W = 5, THUMB_H = 18;
    public static final int TAB_Y = 206, TAB_W = 26, TAB_H = 31, DEREGISTER_X = 8, REGISTER_X = 36;
    public static int labelMiddleWidth(int textWidth) { return Math.clamp(textWidth + 5, 12, LIST_W - 31); }
    public static int maxScroll(int count) { return Math.max(0, count - VISIBLE_ROWS); }
    public static int thumbOffset(int row, int count) {
        int max = maxScroll(count);
        return max == 0 ? 0 : Math.round(Math.clamp(row, 0, max) * (SCROLL_H - THUMB_H) / (float)max);
    }
    public static int scrollAt(double y, int count) {
        return (int)Math.round(Math.clamp((y - SCROLL_Y - THUMB_H / 2.0) / (SCROLL_H - THUMB_H), 0, 1) * maxScroll(count));
    }
    private PlayerTradeCoreLayout() {}
}
