package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.GuiExitKey;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

abstract class CargoScreen extends Screen {
    protected CargoScreen(Component title) { super(title); }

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
