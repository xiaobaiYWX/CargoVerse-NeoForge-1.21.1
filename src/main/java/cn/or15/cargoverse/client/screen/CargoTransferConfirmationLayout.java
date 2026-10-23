package cn.or15.cargoverse.client.screen;

/** Native atlas coordinates; the unloading atlas stores its full progress fill below the panel. */
record CargoTransferConfirmationLayout(int atlasHeight, int panelHeight, int actionY, int detailY) {
    static final int WIDTH = 256;
    static final int PROGRESS_X = 37;
    static final int PROGRESS_WIDTH = 182;
    static final int PROGRESS_HEIGHT = 5;
    static final int FILL_SOURCE_Y = 251;
    static final int LICENSE_BAR_Y = 151;
    static final int REPUTATION_BAR_Y = 170;
    static final CargoTransferConfirmationLayout LOADING = new CargoTransferConfirmationLayout(198, 198, 134, 161);
    static final CargoTransferConfirmationLayout UNLOADING = new CargoTransferConfirmationLayout(256, 247, 184, 211);

    static TextBox metricValueBox(int labelY) { return new TextBox(102, labelY + 12, 83, 16); }
    static TextBox metricDeltaBox(int labelY) { return new TextBox(194, labelY + 12, 46, 16); }
    static int detailLeft(int column) { return 8 + column * 82; }
    static int detailCenter(int column) { return detailLeft(column) + 38; }
    int detailLabelY() { return detailY + 3; }
    int detailValueY() { return detailY + 16; }
    static int progressTextY(int barY) { return barY - 7; }
    static final int CONFIRM_TEXT_Y = 6;

    record TextBox(int x, int y, int width, int height) {
        float textX(float scaledWidth) { return x + (width - scaledWidth) / 2.0F; }
        float textY(float scaledHeight) { return y + (height - scaledHeight) / 2.0F; }
    }

    static int filledPixels(double current, double maximum) {
        if (!Double.isFinite(current) || !Double.isFinite(maximum)) return 0;
        if (maximum <= 0) return PROGRESS_WIDTH;
        return (int) Math.round(PROGRESS_WIDTH * Math.clamp(current / maximum, 0.0D, 1.0D));
    }
}
