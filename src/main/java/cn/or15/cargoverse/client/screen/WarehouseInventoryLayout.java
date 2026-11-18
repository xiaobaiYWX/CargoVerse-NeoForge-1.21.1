package cn.or15.cargoverse.client.screen;

/** All coordinates are native atlas pixels; the two visible rows scroll by one row. */
public final class WarehouseInventoryLayout {
    public static final int WIDTH = 256, PANEL_HEIGHT = 208, HEIGHT = 238;
    public static final int COLUMNS = 5, VISIBLE_ROWS = 2;
    public static final int GRID_X = 16, GRID_Y = 49, CELL_W = 40, CELL_H = 54, STEP_X = 44, STEP_Y = 58;
    public static final int SCROLL_X = 241, SCROLL_Y = GRID_Y, SCROLL_H = 112;
    public static final int SCROLL_W = 5, SCROLL_THUMB_H = 18, SCROLL_U = 94, SCROLL_V = 238;
    public static final int SEARCH_X = 20, SEARCH_Y = 24, SEARCH_W = 136;
    public static final int PRICE_X = 23, PRICE_Y = 176, PRICE_W = 111;
    public static final int TYPE_PANEL_X = 172, TYPE_PANEL_U = 172, TYPE_PANEL_V = 208, TYPE_PANEL_W = 84, TYPE_PANEL_H = 30;
    public static final int TYPE_BUTTON_Y = PANEL_HEIGHT + 2, TYPE_BUTTON_SIZE = 18;
    public static final int SALE_ARROW_U = 99, PURCHASE_ARROW_U = 107, STATUS_V = 246;
    public static final int DISCONNECTED_U = 115, DISCONNECTED_W = 9, CONNECTED_U = 125, CONNECTED_W = 11, STATUS_H = 10;
    public static final int STATIONS_X = WIDTH, STATIONS_Y = 16, STATION_W = 116, STATION_H = 18;
    public static final int STATION_STEP = 22, VISIBLE_STATIONS = 9, STATION_U = 40, STATION_V = 220, STATION_SOURCE_W = 89;
    public static final int TOTAL_WIDTH = WIDTH + STATION_W;
    public static int maxStationScroll(int count) { return Math.max(0, count - VISIBLE_STATIONS); }
    public static boolean overStations(double x, double y) {
        return x >= STATIONS_X && x < TOTAL_WIDTH && y >= STATIONS_Y
            && y < STATIONS_Y + STATION_STEP * VISIBLE_STATIONS;
    }
    private WarehouseInventoryLayout() {}
    public static int x(int cell) { return GRID_X + cell % COLUMNS * STEP_X; }
    public static int y(int cell) { return GRID_Y + cell / COLUMNS * STEP_Y; }
    public static int typeButtonX(int index) { return 181 + index * 23; }
    public static int maxScrollRow(int count) {
        return Math.max(0, (count + COLUMNS - 1) / COLUMNS - VISIBLE_ROWS);
    }
    public static int scrollThumbOffset(int row, int count) {
        int maximum = maxScrollRow(count);
        return maximum == 0 ? 0 : Math.round(Math.clamp(row, 0, maximum) * (SCROLL_H - SCROLL_THUMB_H) / (float) maximum);
    }
    public static int scrollRowAt(double localY, int count) {
        double fraction = (localY - SCROLL_Y - SCROLL_THUMB_H / 2.0) / (SCROLL_H - SCROLL_THUMB_H);
        return (int) Math.round(Math.clamp(fraction, 0, 1) * maxScrollRow(count));
    }
    public static int hitCell(double x, double y) {
        for (int i = 0; i < COLUMNS * VISIBLE_ROWS; i++)
            if (x >= x(i) && x < x(i) + CELL_W && y >= y(i) && y < y(i) + CELL_H) return i;
        return -1;
    }
}
