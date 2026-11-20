package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.blockentity.AutomaticCargoUnloaderBlockEntity;
import cn.or15.cargoverse.menu.AutomaticCargoUnloaderMenu;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class AutomaticCargoUnloaderScreen extends AbstractContainerScreen<AutomaticCargoUnloaderMenu> {
    private static final ResourceLocation ATLAS = ResourceLocation.parse("cargoverse:textures/gui/automatic_cargo_unloader.png");
    private static final String LANG = "screen.cargoverse.automatic_cargo_unloader.";
    private static final int BUTTON_Y = 25, BUTTON_SIZE = 18;
    private static final int EXISTING = 13, ANY = 31, ALL = 76, FIXED = 94, AMOUNT = 115;
    private static final int CONFIRM_X = 140, CONFIRM_Y = 57;
    private boolean initialized, existingOnly, fixedAmount;
    private int amount;
    private ScrollInput amountInput;

    public AutomaticCargoUnloaderScreen(AutomaticCargoUnloaderMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 165;
        imageHeight = 81;
    }

    @Override protected void init() {
        super.init();
        if (!initialized) {
            initialized = true;
            existingOnly = menu.existingOnly();
            fixedAmount = menu.fixedAmount();
            amount = menu.amount();
        }
        amountInput = addRenderableWidget(new ScrollInput(leftPos + AMOUNT, topPos + BUTTON_Y, 43, BUTTON_SIZE)
            .withRange(1, AutomaticCargoUnloaderBlockEntity.MAX_AMOUNT + 1)
            .withShiftStep(10)
            .titled(Component.translatable(LANG + "amount"))
            .setState(amount).calling(value -> amount = value));
        amountInput.onChanged();
        setFixedAmount(fixedAmount);
    }

    @Override protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        graphics.blit(ATLAS, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
        drawSelection(graphics, existingOnly ? EXISTING : ANY);
        drawSelection(graphics, fixedAmount ? FIXED : ALL);
        if (fixedAmount) {
            if (amountInput.isMouseOver(mouseX, mouseY))
                graphics.renderOutline(leftPos + AMOUNT, topPos + BUTTON_Y, 43, BUTTON_SIZE, 0x99FFFFFF);
            AllIcons.I_SCROLL.render(graphics, leftPos + 141, topPos + BUTTON_Y + 1);
            graphics.drawCenteredString(font, Integer.toString(amount), leftPos + 130, topPos + 30, 0xFFFFFF);
        }
    }

    private void drawSelection(GuiGraphics graphics, int x) {
        graphics.blit(ATLAS, leftPos + x - 2, topPos + BUTTON_Y - 2, 0, 81, 22, 22, 256, 256);
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawCenteredString(font, title, imageWidth / 2, 4, 0xFFFFFF);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (fixedAmount && amountInput.isMouseOver(mouseX, mouseY)) {
            graphics.renderTooltip(font, amountInput.getToolTip(), Optional.empty(), mouseX, mouseY);
            return;
        }
        String tooltip = over(EXISTING, BUTTON_Y, BUTTON_SIZE, mouseX, mouseY) ? "existing"
            : over(ANY, BUTTON_Y, BUTTON_SIZE, mouseX, mouseY) ? "any"
            : over(ALL, BUTTON_Y, BUTTON_SIZE, mouseX, mouseY) ? "all"
            : over(FIXED, BUTTON_Y, BUTTON_SIZE, mouseX, mouseY) ? "fixed"
            : over(CONFIRM_X, CONFIRM_Y, BUTTON_SIZE, mouseX, mouseY) ? "apply" : null;
        if (tooltip != null) graphics.renderTooltip(font, Component.translatable(LANG + tooltip), mouseX, mouseY);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 0) {
            if (over(EXISTING, BUTTON_Y, BUTTON_SIZE, x, y)) { existingOnly = true; return true; }
            if (over(ANY, BUTTON_Y, BUTTON_SIZE, x, y)) { existingOnly = false; return true; }
            if (over(ALL, BUTTON_Y, BUTTON_SIZE, x, y)) { setFixedAmount(false); return true; }
            if (over(FIXED, BUTTON_Y, BUTTON_SIZE, x, y)) { setFixedAmount(true); return true; }
            if (over(CONFIRM_X, CONFIRM_Y, BUTTON_SIZE, x, y) && minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                    AutomaticCargoUnloaderMenu.encode(existingOnly, fixedAmount, amount));
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (fixedAmount && amountInput.isMouseOver(x, y)) return amountInput.mouseScrolled(x, y, horizontal, vertical);
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override protected void containerTick() {
        super.containerTick();
        amountInput.tick();
    }

    private void setFixedAmount(boolean enabled) {
        fixedAmount = enabled;
        amountInput.active = enabled;
        amountInput.visible = enabled;
    }

    private boolean over(int x, int y, int width, double mouseX, double mouseY) {
        return mouseX >= leftPos + x && mouseX < leftPos + x + width
            && mouseY >= topPos + y && mouseY < topPos + y + BUTTON_SIZE;
    }
}
