package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.network.UpdateWarehouseInformationCabinetTradePointPacket;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Traditional UUID editor reserved for CargoVerse administrator mode. */
public final class WarehouseInformationCabinetAdminScreen extends Screen {
    private static final int PANEL_WIDTH = 250;
    private static final int PANEL_HEIGHT = 82;
    private static final int FIELD_WIDTH = 226;
    private static final int FIELD_HEIGHT = 20;
    private static final int TEXT = 0xFFE8D7B2;
    private final BlockPos blockPos;
    private final String originalTradePointId;
    private EditBox tradePointIdBox;
    private boolean saved;

    public WarehouseInformationCabinetAdminScreen(BlockPos blockPos,
                                                   String tradePointId) {
        super(Component.translatable(
            "screen.cargoverse.warehouse_information_cabinet_admin.title"));
        this.blockPos = blockPos.immutable();
        this.originalTradePointId = TradePointIds.effective(tradePointId);
    }

    @Override
    protected void init() {
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        this.tradePointIdBox = new EditBox(this.font, left + 12, top + 40,
            FIELD_WIDTH, FIELD_HEIGHT, Component.translatable(
                "screen.cargoverse.warehouse_information_cabinet_admin.trade_point_id"));
        this.tradePointIdBox.setMaxLength(TradePointIds.MAX_LENGTH);
        this.tradePointIdBox.setValue(this.originalTradePointId);
        addWidget(this.tradePointIdBox);
        setInitialFocus(this.tradePointIdBox);
        this.tradePointIdBox.setFocused(true);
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
            this.width / 2, top + 9, TEXT);
        graphics.drawString(this.font, Component.translatable(
                "screen.cargoverse.warehouse_information_cabinet_admin.trade_point_id"),
            left + 12, top + 27, TEXT, false);
        if (this.tradePointIdBox != null) {
            this.tradePointIdBox.render(graphics, mouseX, mouseY, partialTick);
        }
        graphics.drawCenteredString(this.font, Component.translatable(
                "screen.cargoverse.warehouse_information_cabinet_admin.auto_save"),
            this.width / 2, top + 65, 0xFF9D927F);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.tradePointIdBox != null && this.tradePointIdBox.isFocused()
            && this.minecraft != null
            && this.minecraft.options.keyInventory.matches(keyCode, scanCode)) return true;
        if (keyCode == 257 || keyCode == 335) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        save();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void save() {
        if (this.saved) return;
        this.saved = true;
        String value = TradePointIds.normalize(this.tradePointIdBox == null
            ? this.originalTradePointId : this.tradePointIdBox.getValue());
        if (value.isBlank()) value = TradePointIds.DEFAULT;
        if (!value.equals(this.originalTradePointId)) {
            PacketDistributor.sendToServer(
                new UpdateWarehouseInformationCabinetTradePointPacket(
                    this.blockPos, value));
        }
    }
}
