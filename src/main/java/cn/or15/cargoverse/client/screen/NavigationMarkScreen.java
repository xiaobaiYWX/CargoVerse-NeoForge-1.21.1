package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.blockentity.NavigationMarkBlockEntity;
import cn.or15.cargoverse.network.UpdateNavigationMarkSettingsPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Minimal non-container editor; closing the screen commits the current name. */
public final class NavigationMarkScreen extends Screen {
    private static final int PANEL_WIDTH = 224;
    private static final int PANEL_HEIGHT = 112;
    private static final int FIELD_WIDTH = 190;
    private static final int FIELD_HEIGHT = 20;
    private static final int TEXT = 0xFFE8D7B2;

    private final BlockPos blockPos;
    private final String originalName;
    private final boolean originalShared;
    private final boolean editable;
    private EditBox nameBox;
    private Button sharedButton;
    private boolean shared;
    private boolean saved;

    public NavigationMarkScreen(BlockPos blockPos, String name, boolean shared,
                                boolean editable) {
        super(Component.translatable("screen.cargoverse.navigation_mark.title"));
        this.blockPos = blockPos.immutable();
        this.originalName = NavigationMarkBlockEntity.normalizeName(name);
        this.originalShared = shared;
        this.shared = shared;
        this.editable = editable;
    }

    @Override
    protected void init() {
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        this.nameBox = new EditBox(this.font, left + (PANEL_WIDTH - FIELD_WIDTH) / 2,
            top + 42, FIELD_WIDTH, FIELD_HEIGHT,
            Component.translatable("screen.cargoverse.navigation_mark.name"));
        this.nameBox.setMaxLength(NavigationMarkBlockEntity.MAX_NAME_LENGTH);
        this.nameBox.setValue(this.originalName);
        this.nameBox.setEditable(this.editable);
        // Keep the edit box interactive, but render it explicitly after the
        // screen background pass so the background blur cannot include it.
        addWidget(this.nameBox);
        this.sharedButton = Button.builder(sharedLabel(), button -> {
            this.shared = !this.shared;
            button.setMessage(sharedLabel());
        }).bounds(left + (PANEL_WIDTH - FIELD_WIDTH) / 2,
            top + 72, FIELD_WIDTH, FIELD_HEIGHT).build();
        this.sharedButton.active = this.editable;
        addWidget(this.sharedButton);
        if (this.editable) {
            setInitialFocus(this.nameBox);
            this.nameBox.setFocused(true);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Screen renders its background (including vanilla's blur) first.
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, this.width, this.height, 0x99000000);
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        UiSkin.drawCargoVersePanel(graphics, left, top, PANEL_WIDTH, PANEL_HEIGHT);
        graphics.drawCenteredString(this.font, this.title,
            this.width / 2, top + 11, TEXT);
        graphics.drawString(this.font,
            Component.translatable("screen.cargoverse.navigation_mark.name"),
            left + 17, top + 30, TEXT, false);
        if (this.nameBox != null) {
            this.nameBox.render(graphics, mouseX, mouseY, partialTick);
        }
        if (this.sharedButton != null) {
            this.sharedButton.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.nameBox != null && this.nameBox.isFocused()
            && this.minecraft != null
            && this.minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            return true;
        }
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
        if (this.saved || !this.editable) return;
        this.saved = true;
        String name = NavigationMarkBlockEntity.normalizeName(
            this.nameBox == null ? this.originalName : this.nameBox.getValue());
        if (!name.equals(this.originalName) || this.shared != this.originalShared) {
            PacketDistributor.sendToServer(
                new UpdateNavigationMarkSettingsPacket(this.blockPos, name, this.shared));
        }
    }

    private Component sharedLabel() {
        return Component.translatable("screen.cargoverse.navigation_mark.shared",
            Component.translatable(this.shared
                ? "screen.cargoverse.navigation_mark.shared.on"
                : "screen.cargoverse.navigation_mark.shared.off"));
    }
}
