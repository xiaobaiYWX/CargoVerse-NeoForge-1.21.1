package cn.or15.cargoverse.menu;

/** Naming panel and vanilla inventory, with four station labels to their left. Safe on both logical sides. */
public final class BeaconSettingsLayout {
    public static final int MAIN_X = 97, MAIN_WIDTH = 176;
    public static final int WIDTH = MAIN_X + MAIN_WIDTH, HEIGHT = 178, PANEL_X = MAIN_X + 1, PANEL_WIDTH = 174, PANEL_HEIGHT = 78;
    public static final int NAME_X = MAIN_X + 16, NAME_Y = 25, NAME_WIDTH = 144;
    public static final int COMPASS_X = MAIN_X + 14, COMPASS_Y = 55;
    public static final int BIND_X = MAIN_X + 121, SAVE_X = MAIN_X + 150, BUTTON_Y = 54, BUTTON_SIZE = 18;
    public static final int INVENTORY_BG_Y = 82, INVENTORY_Y = 96, HOTBAR_Y = 154;
    public static final int STATIONS_X = 0, STATIONS_Y = 0, STATION_WIDTH = 93, STATION_HEIGHT = 18, STATION_STEP = 20, VISIBLE_STATIONS = 4;
    public static final int STATION_U = 0, STATION_V = 78, CHECK_U = 93, CHECK_V = 86, CHECK_WIDTH = 11, CHECK_HEIGHT = 10;
    public static int maxStationScroll(int count) { return Math.max(0, count - VISIBLE_STATIONS); }
    private BeaconSettingsLayout() {}
}
