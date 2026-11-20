package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.GuiExitKey;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

abstract class CargoMenuScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    protected CargoMenuScreen(M menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    protected void saveAndExit() { onClose(); }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return GuiExitKey.handle(this, minecraft, keyCode, scanCode, modifiers, this::saveAndExit)
            || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        GuiExitKey.blurInputOutside(this, mouseX, mouseY, button);
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
