package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.ShopTerminalMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class ShopTerminalScreen extends AbstractContainerScreen<ShopTerminalMenu> {
    private final ShopCatalogPanel catalog = new ShopCatalogPanel();
    private final ShopCartState cart = new ShopCartState();
    private final ShopCartPileRenderer cartRenderer = new ShopCartPileRenderer();
    private final ShopCommodityDetailPanel detailPanel = new ShopCommodityDetailPanel();
    private final ShopCheckoutController checkoutController;
    private EditBox quantityBox;
    private EditBox tradePointIdBox;

    public ShopTerminalScreen(ShopTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        checkoutController = new ShopCheckoutController(menu, cart);
        CargoVerseGuiScaleGuard.acquire(ShopTerminalLayout.WIDTH, ShopTerminalLayout.HEIGHT);
        imageWidth = ShopTerminalLayout.WIDTH;
        imageHeight = ShopTerminalLayout.HEIGHT;
        inventoryLabelY = 10000;
        titleLabelY = 10000;
    }

    @Override
    protected void init() {
        super.init();
        quantityBox = new EditBox(font, leftPos + ShopTerminalLayout.QTY_X, topPos + ShopTerminalLayout.QTY_Y,
            ShopTerminalLayout.QTY_W, ShopTerminalLayout.QTY_H, Component.translatable("screen.cargoverse.shop.quantity"));
        quantityBox.setValue("1");
        quantityBox.setFilter(value -> value.isEmpty() || value.matches("\\d{0,3}"));
        addRenderableWidget(quantityBox);
        if (menu.isAdminMode()) {
            tradePointIdBox = new EditBox(font, leftPos + ShopTerminalLayout.TRADE_POINT_ID_X, topPos + ShopTerminalLayout.TRADE_POINT_ID_Y,
                ShopTerminalLayout.LIST_W, 18, Component.translatable("screen.cargoverse.shop.tradePointId"));
            tradePointIdBox.setMaxLength(64);
            tradePointIdBox.setValue(menu.getTradePointId());
            addRenderableWidget(tradePointIdBox);
        }
        addButton("-", 232, button -> adjustQuantity(-1));
        addButton("+", 254, button -> adjustQuantity(1));
        addRenderableWidget(Button.builder(Component.translatable("screen.cargoverse.shop.button.add_to_cart"), button -> checkoutController.add(selected(), quantity()))
            .bounds(leftPos + 282, topPos + ShopTerminalLayout.BUTTON_Y, 70, ShopTerminalLayout.BUTTON_H).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.cargoverse.shop.button.checkout"), button -> checkoutController.checkout())
            .bounds(leftPos + 354, topPos + ShopTerminalLayout.BUTTON_Y, 49, ShopTerminalLayout.BUTTON_H).build());
    }

    private void addButton(String label, int x, Button.OnPress action) {
        addRenderableWidget(Button.builder(Component.literal(label), action).bounds(leftPos + x, topPos + ShopTerminalLayout.BUTTON_Y,
            ShopTerminalLayout.BUTTON_H, ShopTerminalLayout.BUTTON_H).build());
    }

    @Override
    public void removed() {
        if (menu.isAdminMode() && tradePointIdBox != null) checkoutController.saveTradePointId(tradePointIdBox.getValue());
        super.removed();
        CargoVerseGuiScaleGuard.release();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        UiSkin.drawCargoVersePanel(graphics, leftPos + ShopTerminalLayout.LIST_X, topPos + ShopTerminalLayout.LIST_Y, ShopTerminalLayout.LIST_W, ShopTerminalLayout.LIST_H);
        UiSkin.drawCargoVersePanel(graphics, leftPos + ShopTerminalLayout.PREVIEW_X, topPos + ShopTerminalLayout.PREVIEW_Y, ShopTerminalLayout.PREVIEW_W, ShopTerminalLayout.PREVIEW_H);
        UiSkin.drawCargoVersePanel(graphics, leftPos + ShopTerminalLayout.INFO_X, topPos + ShopTerminalLayout.INFO_Y, ShopTerminalLayout.INFO_W, ShopTerminalLayout.INFO_H);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        label(graphics, "label.trade_list", ShopTerminalLayout.LIST_X + 8, ShopTerminalLayout.LIST_Y + 8);
        label(graphics, "label.preview", ShopTerminalLayout.PREVIEW_X + 8, ShopTerminalLayout.PREVIEW_Y + 8);
        label(graphics, "label.info", ShopTerminalLayout.INFO_X + 8, ShopTerminalLayout.INFO_Y + 8);
        catalog.render(graphics, font, menu.getCommodities());
        detailPanel.render(graphics, font, selected());
        cartRenderer.render(graphics, font, cart, menu.getCommodities());
        graphics.drawString(font, checkoutController.feedback(), ShopTerminalLayout.QTY_X,
            ShopTerminalLayout.BUTTON_Y + ShopTerminalLayout.BUTTON_H + 8, 0xFF9BE087, false);
        if (menu.isAdminMode()) label(graphics, "label.tradePointId", ShopTerminalLayout.TRADE_POINT_ID_X, ShopTerminalLayout.TRADE_POINT_ID_Y - 11);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int x = (int) mouseX - leftPos, y = (int) mouseY - topPos;
            String removeId = cartRenderer.removeIdAt(x, y, font, cart, menu.getCommodities());
            if (removeId != null) { checkoutController.remove(removeId); return true; }
            if (catalog.selectAt(x, y, menu.getCommodities())) return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (getFocused() instanceof EditBox box && box.isFocused() && minecraft != null && minecraft.options.keyInventory.matches(keyCode, scanCode)) return true;
        if (tradePointIdBox != null && tradePointIdBox.isFocused() && (keyCode == 257 || keyCode == 335)) {
            checkoutController.saveTradePointId(tradePointIdBox.getValue());
            checkoutController.saved();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    public void setFeedback(String message, boolean success) { checkoutController.setFeedback(message, success); }

    private ShopTerminalMenu.CommodityEntry selected() { return catalog.selected(menu.getCommodities()); }
    private int quantity() { try { return Math.max(1, Math.min(999, Integer.parseInt(quantityBox.getValue()))); } catch (NumberFormatException ignored) { return 1; } }
    private void adjustQuantity(int delta) { quantityBox.setValue(Integer.toString(Math.max(1, Math.min(999, quantity() + delta)))); }
    private void label(GuiGraphics graphics, String key, int x, int y) { graphics.drawString(font, Component.translatable("screen.cargoverse.shop." + key), x, y, 0xFFE8D7B2, false); }
}
