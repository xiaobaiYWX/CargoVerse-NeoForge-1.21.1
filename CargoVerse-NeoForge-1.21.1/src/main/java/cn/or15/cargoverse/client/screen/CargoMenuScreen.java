package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
import java.math.BigDecimal;
import java.math.RoundingMode;

import cn.or15.cargoverse.client.gui.GuiExitKey;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

abstract class CargoMenuScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    static String catalogueStock(String key, int amount, int step, boolean unlimited) {
        if (unlimited) return "∞";
        if (CargoSelectors.kind(key) == CargoKind.SOLID) return CargoSelectors.quantity(key, amount);
        return catalogueCount(key, amount, step, false);
    }

    static String catalogueCount(String key, int amount, int step, boolean unlimited) {
        if (unlimited) return "∞";
        if (CargoSelectors.kind(key) == CargoKind.SOLID) return Integer.toString(amount);
        return BigDecimal.valueOf(amount).divide(BigDecimal.valueOf(step), 6, RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString();
    }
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
