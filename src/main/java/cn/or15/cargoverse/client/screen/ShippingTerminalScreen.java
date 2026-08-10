package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.ShippingTerminalMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class ShippingTerminalScreen extends AbstractContainerScreen<ShippingTerminalMenu> {
    private static final String LANG = "screen.cargoverse.shipping_terminal.";
    private final ShippingCargoListPanel cargoList = new ShippingCargoListPanel();
    private final ShippingLicensePanel licensePanel = new ShippingLicensePanel();
    private final ShippingStatsRadarPanel statsPanel = new ShippingStatsRadarPanel();
    private final ShippingCargoPreviewPanel previewPanel = new ShippingCargoPreviewPanel();
    private final ShippingCargoDetailController detailController;

    public ShippingTerminalScreen(ShippingTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        detailController = new ShippingCargoDetailController(menu, cargoList);
        CargoVerseGuiScaleGuard.acquire(ShippingTerminalLayout.WIDTH, ShippingTerminalLayout.HEIGHT);
        imageWidth = ShippingTerminalLayout.WIDTH;
        imageHeight = ShippingTerminalLayout.HEIGHT;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        cargoList.rebuild(menu.getEntries());
        int x = leftPos, y = topPos;
        addSortButton(x + 500, y + 300, "button.sort_status", ShippingCargoListPanel.SortMode.STATUS);
        addSortButton(x + 558, y + 300, "button.sort_price", ShippingCargoListPanel.SortMode.PRICE);
        addSortButton(x + 500, y + 321, "button.sort_type", ShippingCargoListPanel.SortMode.TYPE);
        addSortButton(x + 558, y + 321, "button.sort_level", ShippingCargoListPanel.SortMode.LEVEL);
        detailController.bindDeleteButton(addRenderableWidget(Button.builder(tr("button.delete_cargo"), button -> detailController.deleteSelected())
            .pos(x + ShippingTerminalLayout.INFO_X, y + 300).size(ShippingTerminalLayout.INFO_W, 20).build()));
    }

    private void addSortButton(int x, int y, String key, ShippingCargoListPanel.SortMode mode) {
        addRenderableWidget(Button.builder(tr(key), button -> { cargoList.sortBy(mode, menu.getEntries()); detailController.selectionChanged(); })
            .pos(x, y).size(54, 18).build());
    }

    @Override
    public void removed() { super.removed(); CargoVerseGuiScaleGuard.release(); }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0x99141414);
        panel(graphics, ShippingTerminalLayout.VEHICLE_X, ShippingTerminalLayout.VEHICLE_Y, ShippingTerminalLayout.VEHICLE_W, ShippingTerminalLayout.VEHICLE_H);
        panel(graphics, ShippingTerminalLayout.MODEL_X, ShippingTerminalLayout.MODEL_Y, ShippingTerminalLayout.MODEL_W, ShippingTerminalLayout.MODEL_H);
        panel(graphics, ShippingTerminalLayout.INFO_X, ShippingTerminalLayout.INFO_Y, ShippingTerminalLayout.INFO_W, ShippingTerminalLayout.INFO_H);
        panel(graphics, ShippingTerminalLayout.LIST_X, ShippingTerminalLayout.LIST_Y, ShippingTerminalLayout.LIST_W, ShippingTerminalLayout.LIST_H);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        licensePanel.render(graphics, font, menu.getLicenseProgress());
        statsPanel.render(graphics, font, menu.getShippingStats(), menu.getShippingStatsConfig());
        previewPanel.render(graphics, font, menu, cargoList.selectedEntry());
        detailController.render(graphics, font);
        cargoList.render(graphics, font);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (cargoList.selectAt((int) mouseX - leftPos, (int) mouseY - topPos)) { detailController.selectionChanged(); return true; }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (cargoList.scrollAt((int) mouseX - leftPos, (int) mouseY - topPos, scrollY)) return true;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    public void setFeedback(String message, boolean success) { detailController.setFeedback(message, success); }

    private void panel(GuiGraphics graphics, int x, int y, int width, int height) { UiSkin.drawCargoVersePanel(graphics, leftPos + x, topPos + y, width, height); }
    private static Component tr(String key) { return Component.translatable(LANG + key); }
}
