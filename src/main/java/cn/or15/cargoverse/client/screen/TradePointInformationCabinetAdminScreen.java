package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Read-only UUID viewer available only after server-side administrator validation. */
public final class TradePointInformationCabinetAdminScreen extends Screen {
    private static final int PANEL_WIDTH = 250;
    private static final int PANEL_HEIGHT = 82;
    private static final int FIELD_WIDTH = 226;
    private static final int FIELD_HEIGHT = 20;
    private final String tradePointId;
    private EditBox tradePointIdBox;

    public TradePointInformationCabinetAdminScreen(String tradePointId) {
        super(Component.translatable(
            "screen.cargoverse.trade_point_information_cabinet_admin.title"));
        this.tradePointId = TradePointIds.effective(tradePointId);
    }

    @Override
    protected void init() {
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        this.tradePointIdBox = new EditBox(this.font, left + 12, top + 40,
            FIELD_WIDTH, FIELD_HEIGHT,
            Component.translatable(
                "screen.cargoverse.trade_point_information_cabinet_admin.trade_point_id"));
        this.tradePointIdBox.setMaxLength(TradePointIds.MAX_LENGTH);
        this.tradePointIdBox.setValue(this.tradePointId);
        this.tradePointIdBox.setEditable(false);
        addWidget(this.tradePointIdBox);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY,
                       float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, this.width, this.height, 0x99000000);
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        UiSkin.drawCargoVersePanel(graphics, left, top, PANEL_WIDTH, PANEL_HEIGHT);
        graphics.drawCenteredString(this.font, this.title,
            this.width / 2, top + 9, CargoUiPalette.DEFAULT_TEXT);
        graphics.drawString(this.font, Component.translatable(
                "screen.cargoverse.trade_point_information_cabinet_admin.trade_point_id"),
            left + 12, top + 27, CargoUiPalette.DEFAULT_TEXT, false);
        if (this.tradePointIdBox != null) {
            this.tradePointIdBox.render(graphics, mouseX, mouseY, partialTick);
        }
        graphics.drawCenteredString(this.font, Component.translatable(
                "screen.cargoverse.trade_point_information_cabinet_admin.read_only"),
            this.width / 2, top + 65, CargoUiPalette.MUTED_TEXT);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
