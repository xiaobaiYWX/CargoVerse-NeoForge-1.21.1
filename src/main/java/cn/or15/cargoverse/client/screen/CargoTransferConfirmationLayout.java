package cn.or15.cargoverse.client.screen;

import net.minecraft.resources.ResourceLocation;

/** Native coordinates for the cargo confirmation atlases. */
record CargoTransferConfirmationLayout(ResourceLocation atlas, int atlasHeight, int panelHeight, int actionY, int detailY) {
    static final int WIDTH = 256;
    static final CargoTransferConfirmationLayout LOADING = new CargoTransferConfirmationLayout(
        ResourceLocation.parse("cargoverse:textures/gui/cargo_loading_confirmation.png"), 198, 198, 134, 161);
    static final CargoTransferConfirmationLayout SUPPLY = new CargoTransferConfirmationLayout(
        ResourceLocation.parse("cargoverse:textures/gui/cargo_supply_confirmation.png"), 256, 158, 133, 0);
    static final TextBox SUPPLY_EXPERIENCE_FILL = new TextBox(98, 103, 141, 5);
    static final int SUPPLY_EXPERIENCE_SOURCE_Y = 251;

    static TextBox metricValueBox(int labelY) { return new TextBox(102, labelY + 12, 83, 16); }
    static TextBox metricDeltaBox(int labelY) { return new TextBox(194, labelY + 12, 46, 16); }
    static int detailLeft(int column) { return 8 + column * 82; }
    static int detailCenter(int column) { return detailLeft(column) + 38; }
    int detailLabelY() { return detailY + 3; }
    int detailValueY() { return detailY + 16; }
    static final int CONFIRM_TEXT_Y = 6;

    record TextBox(int x, int y, int width, int height) {
        float textX(float scaledWidth) { return x + (width - scaledWidth) / 2.0F; }
        float textY(float scaledHeight) { return y + (height - scaledHeight) / 2.0F; }
    }
}
