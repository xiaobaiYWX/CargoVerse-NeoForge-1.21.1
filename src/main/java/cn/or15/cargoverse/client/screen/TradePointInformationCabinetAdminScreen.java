package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.network.UpdateTradePointInformationCabinetDefinitionPacket;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Administrator editor for the UUID anchor's trade-point definition. */
public final class TradePointInformationCabinetAdminScreen extends Screen {
    private static final int PANEL_WIDTH = 250;
    private static final int PANEL_HEIGHT = 126;
    private static final int FIELD_WIDTH = 226;
    private static final int FIELD_HEIGHT = 20;
    private final BlockPos blockPos;
    private final String tradePointId;
    private final String originalDefinitionId;
    private EditBox tradePointIdBox;
    private EditBox definitionIdBox;
    private boolean saved;

    public TradePointInformationCabinetAdminScreen(
        BlockPos blockPos, String tradePointId, String definitionId) {
        super(Component.translatable(
            "screen.cargoverse.trade_point_information_cabinet_admin.title"));
        this.blockPos = blockPos.immutable();
        this.tradePointId = TradePointIds.effective(tradePointId);
        this.originalDefinitionId = normalizeDefinition(definitionId);
    }

    @Override
    protected void init() {
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        this.tradePointIdBox = new EditBox(this.font, left + 12, top + 40,
            FIELD_WIDTH, FIELD_HEIGHT, Component.translatable(
                "screen.cargoverse.trade_point_information_cabinet_admin.trade_point_id"));
        this.tradePointIdBox.setMaxLength(TradePointIds.MAX_LENGTH);
        this.tradePointIdBox.setValue(this.tradePointId);
        this.tradePointIdBox.setEditable(false);
        addWidget(this.tradePointIdBox);

        this.definitionIdBox = new EditBox(this.font, left + 12, top + 82,
            FIELD_WIDTH, FIELD_HEIGHT, Component.translatable(
                "screen.cargoverse.trade_point_information_cabinet_admin.trade_point_definition_id"));
        this.definitionIdBox.setMaxLength(256);
        this.definitionIdBox.setValue(this.originalDefinitionId);
        addWidget(this.definitionIdBox);
        setInitialFocus(this.definitionIdBox);
        this.definitionIdBox.setFocused(true);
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
        graphics.drawString(this.font, Component.translatable(
                "screen.cargoverse.trade_point_information_cabinet_admin.trade_point_definition_id"),
            left + 12, top + 69, CargoUiPalette.DEFAULT_TEXT, false);
        if (this.tradePointIdBox != null) {
            this.tradePointIdBox.render(graphics, mouseX, mouseY, partialTick);
        }
        if (this.definitionIdBox != null) {
            this.definitionIdBox.render(graphics, mouseX, mouseY, partialTick);
        }
        graphics.drawCenteredString(this.font, Component.translatable(
                "screen.cargoverse.trade_point_information_cabinet_admin.auto_save"),
            this.width / 2, top + 109, CargoUiPalette.MUTED_TEXT);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.definitionIdBox != null && this.definitionIdBox.isFocused()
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
        String definitionId = normalizeDefinition(this.definitionIdBox == null
            ? this.originalDefinitionId : this.definitionIdBox.getValue());
        if (!definitionId.equals(this.originalDefinitionId)) {
            PacketDistributor.sendToServer(
                new UpdateTradePointInformationCabinetDefinitionPacket(
                    this.blockPos, definitionId));
        }
    }

    private static String normalizeDefinition(String value) {
        String normalized = value == null ? "" : value.trim();
        return normalized.length() <= 256 ? normalized
            : normalized.substring(0, 256);
    }
}
