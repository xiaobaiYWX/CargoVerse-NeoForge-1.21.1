package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.blockentity.NavigationMarkBlockEntity;
import cn.or15.cargoverse.network.UpdatePlayerTradeBeaconSettingsPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Small text-only editor opened by the beacon's physical SET button. */
public final class PlayerTradeBeaconSettingsScreen extends Screen {
    private static final int PANEL_WIDTH = 174;
    private static final int PANEL_HEIGHT = 84;
    private static final int FIELD_WIDTH = 152;
    private static final int TEXT = 0xFFE8D7B2;
    private final BlockPos blockPos;
    private final String originalName;
    private EditBox nameBox;
    private Button doneButton;
    private boolean saved;

    public PlayerTradeBeaconSettingsScreen(BlockPos blockPos, String name) {
        super(Component.translatable(
            "screen.cargoverse.player_trade_beacon.title"));
        this.blockPos = blockPos.immutable();
        this.originalName = NavigationMarkBlockEntity.normalizeName(name);
    }

    @Override protected void init() {
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        nameBox = new EditBox(font, left + 11, top + 29, FIELD_WIDTH, 18,
            Component.translatable(
                "screen.cargoverse.player_trade_beacon.name"));
        nameBox.setMaxLength(NavigationMarkBlockEntity.MAX_NAME_LENGTH);
        nameBox.setValue(originalName);
        addWidget(nameBox);
        doneButton = Button.builder(Component.translatable("gui.done"),
            button -> onClose()).bounds(left + 11, top + 55,
                FIELD_WIDTH, 18).build();
        addWidget(doneButton);
        setInitialFocus(nameBox);
        nameBox.setFocused(true);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY,
                                 float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0x99000000);
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        UiSkin.drawCargoVersePanel(graphics, left, top, PANEL_WIDTH,
            PANEL_HEIGHT);
        graphics.drawCenteredString(font, title, width / 2, top + 7, TEXT);
        graphics.drawString(font, Component.translatable(
            "screen.cargoverse.player_trade_beacon.name"), left + 11,
            top + 18, TEXT, false);
        if (nameBox != null) nameBox.render(graphics, mouseX, mouseY,
            partialTick);
        if (doneButton != null) doneButton.render(graphics, mouseX, mouseY,
            partialTick);
    }

    @Override public boolean keyPressed(int keyCode, int scanCode,
                                        int modifiers) {
        if (nameBox != null && nameBox.isFocused() && minecraft != null
            && minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            return true;
        }
        if (keyCode == 257 || keyCode == 335) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public void removed() {
        save();
        super.removed();
    }

    @Override public boolean isPauseScreen() { return false; }

    private void save() {
        if (saved) return;
        saved = true;
        String name = NavigationMarkBlockEntity.normalizeName(nameBox == null
            ? originalName : nameBox.getValue());
        if (!name.equals(originalName)) {
            PacketDistributor.sendToServer(
                new UpdatePlayerTradeBeaconSettingsPacket(blockPos, name));
        }
    }
}
