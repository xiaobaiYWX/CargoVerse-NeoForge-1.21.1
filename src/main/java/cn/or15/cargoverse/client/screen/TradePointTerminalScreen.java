package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.TradePointTerminalMenu;
import cn.or15.cargoverse.network.dto.TradePointSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class TradePointTerminalScreen extends AbstractContainerScreen<TradePointTerminalMenu> {
    private final TradePointProsperityPanel prosperityPanel = new TradePointProsperityPanel();
    private final TradePointInputInventoryPanel inputInventoryPanel = new TradePointInputInventoryPanel();
    private final TradePointOutputResourcesPanel outputResourcesPanel = new TradePointOutputResourcesPanel();
    private final TradePointInfoPanel infoPanel = new TradePointInfoPanel();
    private final TradePointAdminConfigController adminController;
    private final TradePointStateSyncController stateSync;

    public TradePointTerminalScreen(TradePointTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        CargoVerseGuiScaleGuard.acquire(TradePointScreenLayout.WIDTH, TradePointScreenLayout.HEIGHT);
        this.imageWidth = TradePointScreenLayout.WIDTH;
        this.imageHeight = TradePointScreenLayout.HEIGHT;
        this.inventoryLabelY = 10000;
        this.titleLabelY = 10000;
        this.adminController = new TradePointAdminConfigController(
            menu.getBlockPos(), menu.getTradePointId(), menu.isAdminMode());
        this.stateSync = new TradePointStateSyncController(menu.getBlockPos(), menu.getSnapshot());
    }

    @Override
    public void removed() {
        super.removed();
        CargoVerseGuiScaleGuard.release();
    }

    @Override
    protected void init() {
        super.init();
        this.adminController.init(this.font, this.leftPos, this.topPos,
            widget -> this.addRenderableWidget(widget));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.stateSync.tick();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        this.prosperityPanel.renderBackground(graphics, this.leftPos, this.topPos);
        this.inputInventoryPanel.renderBackground(graphics, this.leftPos, this.topPos);
        this.infoPanel.renderBackground(graphics, this.leftPos, this.topPos);
        this.outputResourcesPanel.renderBackground(graphics, this.leftPos, this.topPos);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        TradePointSnapshot snapshot = this.stateSync.snapshot();
        this.prosperityPanel.render(graphics, this.font, snapshot);
        this.inputInventoryPanel.render(graphics, this.font, snapshot);
        this.infoPanel.render(graphics, this.font, snapshot, this.stateSync.remainingTicks());
        this.outputResourcesPanel.render(graphics, this.font, snapshot);
        this.adminController.renderFooter(graphics, this.font);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return this.adminController.keyPressed(keyCode)
            || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.adminController.mouseClicked(
            mouseX, mouseY, this.leftPos, this.topPos, this.font)) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    public static void handleStateSync(BlockPos pos, TradePointSnapshot snapshot) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof TradePointTerminalScreen screen
            && screen.menu.getBlockPos().equals(pos)) screen.stateSync.apply(snapshot);
    }
}
