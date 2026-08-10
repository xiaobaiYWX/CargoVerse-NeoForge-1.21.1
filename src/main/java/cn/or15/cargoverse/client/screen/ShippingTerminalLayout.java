package cn.or15.cargoverse.client.screen;

final class ShippingTerminalLayout {
    static final int WIDTH = 620;
    static final int HEIGHT = 340;
    static final int VEHICLE_X = 10, VEHICLE_Y = 76, VEHICLE_W = 292, VEHICLE_H = 216;
    static final int MODEL_X = 310, MODEL_Y = 8, MODEL_W = 178, MODEL_H = 180;
    static final int INFO_X = 310, INFO_Y = 196, INFO_W = 178, INFO_H = 96;
    static final int LIST_X = 493, LIST_Y = 8, LIST_W = 112, LIST_H = 288;
    static final int ROW_HEIGHT = 44;

    private ShippingTerminalLayout() {}

    static Rect fillArea(int x, int y, int width, int height) {
        int border = UiSkin.CAROVERSE_PANEL_BORDER;
        return new Rect(x + border, y + border, Math.max(0, width - border * 2), Math.max(0, height - border * 2));
    }

    static Rect contentArea(int x, int y, int width, int height, int padX, int padY) {
        Rect fill = fillArea(x, y, width, height);
        return new Rect(fill.x() + padX, fill.y() + padY,
            Math.max(0, fill.width() - padX * 2), Math.max(0, fill.height() - padY * 2));
    }

    record Rect(int x, int y, int width, int height) {
        boolean contains(int x, int y) {
            return x >= this.x && x < this.x + width && y >= this.y && y < this.y + height;
        }
    }
}
