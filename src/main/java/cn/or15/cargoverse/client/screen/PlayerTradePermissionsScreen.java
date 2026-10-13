package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.network.UpdatePlayerTradePermissionPacket;
import cn.or15.cargoverse.playertrade.PlayerTradeManager;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Owner-only editor for delegated management-terminal access. */
public final class PlayerTradePermissionsScreen extends Screen {
    private static final int PANEL_WIDTH = 310;
    private static final int PANEL_HEIGHT = 190;
    private static final int ROW_COUNT = 5;
    private static final int ROW_HEIGHT = 18;
    private final BlockPos blockPos;
    private List<PlayerTradeManager> managers;
    private int scrollOffset;
    private int selectedIndex = -1;
    private EditBox playerBox;
    private Button addButton;
    private Button removeButton;

    public PlayerTradePermissionsScreen(BlockPos blockPos,
                                        List<PlayerTradeManager> managers) {
        super(Component.translatable(
            "screen.cargoverse.player_trade_permissions.title"));
        this.blockPos = blockPos.immutable();
        this.managers = List.copyOf(managers);
    }

    public boolean accepts(BlockPos pos) { return blockPos.equals(pos); }

    public void update(List<PlayerTradeManager> next) {
        var selectedId = selectedIndex >= 0 && selectedIndex < managers.size()
            ? managers.get(selectedIndex).playerId() : null;
        managers = List.copyOf(next);
        selectedIndex = selectedId == null ? -1 : find(selectedId);
        clampScroll();
        refreshButtons();
    }

    @Override protected void init() {
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        playerBox = new EditBox(font, left + 12, top + 139, 180, 20,
            Component.translatable(
                "screen.cargoverse.player_trade_permissions.player"));
        playerBox.setMaxLength(PlayerTradeManager.MAX_NAME_LENGTH);
        playerBox.setHint(Component.translatable(
            "screen.cargoverse.player_trade_permissions.player"));
        addWidget(playerBox);
        addButton = Button.builder(Component.translatable(
            "screen.cargoverse.player_trade_permissions.add"),
            ignored -> add()).bounds(left + 198, top + 139, 48, 20).build();
        removeButton = Button.builder(Component.translatable(
            "screen.cargoverse.player_trade_permissions.remove"),
            ignored -> remove()).bounds(left + 250, top + 139, 48, 20).build();
        addWidget(addButton);
        addWidget(removeButton);
        setInitialFocus(playerBox);
        playerBox.setFocused(true);
        refreshButtons();
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY,
                                 float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0x99000000);
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        UiSkin.drawCargoVersePanel(graphics, left, top, PANEL_WIDTH,
            PANEL_HEIGHT);
        graphics.drawCenteredString(font, title, width / 2, top + 9,
            CargoUiPalette.DEFAULT_TEXT);
        graphics.drawString(font, Component.translatable(
            "screen.cargoverse.player_trade_permissions.list"), left + 12,
            top + 25, CargoUiPalette.DEFAULT_TEXT, false);
        int listTop = top + 39;
        graphics.fill(left + 11, listTop - 1, left + PANEL_WIDTH - 11,
            listTop + ROW_COUNT * ROW_HEIGHT + 1, 0xFF171A1D);
        for (int row = 0; row < ROW_COUNT; row++) {
            int index = scrollOffset + row;
            int y = listTop + row * ROW_HEIGHT;
            if (index == selectedIndex) graphics.fill(left + 12, y,
                left + PANEL_WIDTH - 12, y + ROW_HEIGHT - 1,
                CargoUiPalette.SELECTION_BACKGROUND);
            if (index >= managers.size()) continue;
            PlayerTradeManager manager = managers.get(index);
            graphics.drawString(font, manager.playerName(), left + 17, y + 5,
                CargoUiPalette.DEFAULT_TEXT, false);
            String id = manager.playerId().toString().substring(0, 8);
            graphics.drawString(font, id, left + PANEL_WIDTH - 17
                - font.width(id), y + 5, CargoUiPalette.MUTED_TEXT, false);
        }
        if (playerBox != null) playerBox.render(graphics, mouseX, mouseY,
            partialTick);
        if (addButton != null) addButton.render(graphics, mouseX, mouseY,
            partialTick);
        if (removeButton != null) removeButton.render(graphics, mouseX,
            mouseY, partialTick);
        graphics.drawString(font, Component.translatable(
            "screen.cargoverse.player_trade_permissions.hint"), left + 12,
            top + 166, CargoUiPalette.MUTED_TEXT, false);
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY,
                                          int button) {
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2 + 39;
        if (button == 0 && mouseX >= left + 12
            && mouseX < left + PANEL_WIDTH - 12 && mouseY >= top
            && mouseY < top + ROW_COUNT * ROW_HEIGHT) {
            int index = scrollOffset + (int)((mouseY - top) / ROW_HEIGHT);
            selectedIndex = index < managers.size() ? index : -1;
            refreshButtons();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY,
                                            double scrollX, double scrollY) {
        if (scrollY != 0.0D && managers.size() > ROW_COUNT) {
            scrollOffset -= (int)Math.signum(scrollY);
            clampScroll();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override public boolean keyPressed(int keyCode, int scanCode,
                                        int modifiers) {
        if (playerBox != null && playerBox.isFocused() && minecraft != null
            && minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            return true;
        }
        if (keyCode == 257 || keyCode == 335) {
            add();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean isPauseScreen() { return false; }

    private void add() {
        String reference = playerBox == null ? "" : playerBox.getValue().trim();
        if (reference.isBlank()) return;
        PacketDistributor.sendToServer(new UpdatePlayerTradePermissionPacket(
            blockPos, UpdatePlayerTradePermissionPacket.Operation.ADD,
            reference));
        playerBox.setValue("");
    }

    private void remove() {
        if (selectedIndex < 0 || selectedIndex >= managers.size()) return;
        PacketDistributor.sendToServer(new UpdatePlayerTradePermissionPacket(
            blockPos, UpdatePlayerTradePermissionPacket.Operation.REMOVE,
            managers.get(selectedIndex).playerId().toString()));
    }

    private void refreshButtons() {
        if (removeButton != null) removeButton.active = selectedIndex >= 0
            && selectedIndex < managers.size();
    }

    private void clampScroll() {
        scrollOffset = Math.clamp(scrollOffset, 0,
            Math.max(0, managers.size() - ROW_COUNT));
    }

    private int find(java.util.UUID playerId) {
        for (int index = 0; index < managers.size(); index++) {
            if (managers.get(index).playerId().equals(playerId)) return index;
        }
        return -1;
    }
}
