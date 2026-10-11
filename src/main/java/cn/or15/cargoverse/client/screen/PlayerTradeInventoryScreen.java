package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** First-pass inventory-management UI for player trade points. */
public final class PlayerTradeInventoryScreen
    extends AbstractContainerScreen<PlayerTradeInventoryMenu> {
    public PlayerTradeInventoryScreen(PlayerTradeInventoryMenu menu,
                                      Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 200;
        imageHeight = 122;
    }

    @Override protected void init() {
        super.init();
        addButton(8, 18, 20, "<", PlayerTradeInventoryMenu.PREVIOUS);
        addButton(172, 18, 20, ">", PlayerTradeInventoryMenu.NEXT);
        addButton(8, 55, 88, "收购", PlayerTradeInventoryMenu.TOGGLE_PURCHASE);
        addButton(104, 55, 88, "出售", PlayerTradeInventoryMenu.TOGGLE_SALE);
        addButton(8, 88, 26, "-", PlayerTradeInventoryMenu.PURCHASE_MINUS);
        addButton(38, 88, 26, "+", PlayerTradeInventoryMenu.PURCHASE_PLUS);
        addButton(71, 88, 26, "-", PlayerTradeInventoryMenu.SALE_MINUS);
        addButton(101, 88, 26, "+", PlayerTradeInventoryMenu.SALE_PLUS);
        addButton(134, 88, 26, "-", PlayerTradeInventoryMenu.CAPACITY_MINUS);
        addButton(166, 88, 26, "+", PlayerTradeInventoryMenu.CAPACITY_PLUS);
    }

    private void addButton(int x, int y, int width, String label, int id) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                    id);
            }
        }).bounds(leftPos + x, topPos + y, width, 20).build());
    }

    @Override protected void renderBg(GuiGraphics graphics, float partialTick,
                                      int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth,
            topPos + imageHeight, 0xF020252B);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight,
            0xFFB98A4A);
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX,
                                          int mouseY) {
        graphics.drawCenteredString(font, title, imageWidth / 2, 6,
            0xFFE8D3A4);
        graphics.drawCenteredString(font, menu.selectedGoodName(),
            imageWidth / 2, 22, 0xFFFFFFFF);
        graphics.drawString(font, "库存 " + menu.data(2) + " / "
            + menu.data(3), 8, 43, 0xFFD8D8D8, false);
        graphics.drawString(font, "完整度 " + menu.data(4) / 10 + "%", 112,
            43, 0xFFD8D8D8, false);
        graphics.drawString(font, "收购价 " + menu.data(5), 8, 78,
            0xFFD8D8D8, false);
        graphics.drawString(font, "售价 " + menu.data(6), 71, 78,
            0xFFD8D8D8, false);
        graphics.drawString(font, "容量", 145, 78, 0xFFD8D8D8, false);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY,
                                 float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
