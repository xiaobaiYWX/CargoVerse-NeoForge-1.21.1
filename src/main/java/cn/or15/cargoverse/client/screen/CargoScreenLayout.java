package cn.or15.cargoverse.client.screen;

/** Shared panel geometry for the buy and sell terminal screens. */
final class CargoScreenLayout {
    private CargoScreenLayout() {}

    static Rect contentArea(int x, int y, int width, int height, int padX, int padY) {
        Rect fill = fillArea(x, y, width, height);
        int contentX = fill.x + padX;
        int contentY = fill.y + padY;
        return new Rect(contentX, contentY, Math.max(0, fill.width - padX * 2),
            Math.max(0, fill.height - padY * 2));
    }

    static Rect fillArea(int x, int y, int width, int height) {
        int border = UiSkin.CAROVERSE_PANEL_BORDER;
        return new Rect(x + border, y + border, Math.max(0, width - border * 2),
            Math.max(0, height - border * 2));
    }

    record Rect(int x, int y, int width, int height) {
        boolean contains(double localX, double localY) {
            return localX >= x && localX < x + width && localY >= y && localY < y + height;
        }
    }
}
