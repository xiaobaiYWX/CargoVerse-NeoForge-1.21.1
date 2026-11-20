package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoGuiButton;
import cn.or15.cargoverse.client.gui.GuiButtonFeedback;
import cn.or15.cargoverse.blockentity.AutomaticCargoMachineBlockEntity;
import cn.or15.cargoverse.menu.AutomaticCargoUnloaderMenu;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class AutomaticCargoUnloaderScreen extends CargoMenuScreen<AutomaticCargoUnloaderMenu> {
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
            .withRange(1, AutomaticCargoMachineBlockEntity.MAX_AMOUNT + 1)
            .withShiftStep(10)
            .titled(Component.translatable(LANG + "amount"))
            .setState(amount).calling(value -> amount = value));
        amountInput.onChanged();
        setFixedAmount(fixedAmount);
        atlasButton(EXISTING, BUTTON_Y, "existing", () -> existingOnly = true);
        atlasButton(ANY, BUTTON_Y, "any", () -> existingOnly = false);
        atlasButton(ALL, BUTTON_Y, "all", () -> setFixedAmount(false));
        atlasButton(FIXED, BUTTON_Y, "fixed", () -> setFixedAmount(true));
        atlasButton(CONFIRM_X, CONFIRM_Y, "apply", this::saveAndExit);
    }

    private void atlasButton(int x, int y, String key, Runnable action) {
        var label = Component.translatable(LANG + key);
        var button = addRenderableWidget(CargoGuiButton.atlas(leftPos + x, topPos + y, BUTTON_SIZE, BUTTON_SIZE, label, action));
        button.setTooltip(Tooltip.create(label));
    }

    @Override protected void saveAndExit() {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
            AutomaticCargoUnloaderMenu.encode(existingOnly, fixedAmount, amount));
    }

    @Override protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        graphics.blit(ATLAS, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
        drawSelection(graphics, existingOnly ? EXISTING : ANY);
        drawSelection(graphics, fixedAmount ? FIXED : ALL);
        if (fixedAmount) {
            GuiButtonFeedback.draw(graphics, leftPos + AMOUNT, topPos + BUTTON_Y, 43, BUTTON_SIZE,
                amountInput.isMouseOver(mouseX, mouseY));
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

}
