
package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.PlayerTradeBeaconMenu;
import cn.or15.cargoverse.network.UpdatePlayerTradeBeaconSettingsPacket;
import cn.or15.cargoverse.trademap.TradeMapMarkerNames;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import static cn.or15.cargoverse.menu.BeaconSettingsLayout.*;

/** A real menu owns the temporary item; this screen only draws the atlas and submits explicit actions. */
public final class PlayerTradeBeaconSettingsScreen extends AbstractContainerScreen<PlayerTradeBeaconMenu> {
    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath("cargoverse",
        "textures/gui/player_trade_beacon.png");
    private static final ResourceLocation INVENTORY = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private EditBox nameBox;
    private AtlasButton bindButton;
    private String draft;

    public PlayerTradeBeaconSettingsScreen(PlayerTradeBeaconMenu menu, Inventory inventory, Component title) {
        super(menu,inventory,title);
        imageWidth = WIDTH; imageHeight = HEIGHT;
        draft = menu.initialName();
    }
    private static net.minecraft.network.chat.MutableComponent text(String key) {
        return Component.translatable("screen.cargoverse.player_trade_beacon." + key);
    }
    @Override protected void init() {
        super.init();
        nameBox = addRenderableWidget(new EditBox(font,leftPos + NAME_X,topPos + NAME_Y,NAME_WIDTH,12,text("name")));
        nameBox.setBordered(false);
        nameBox.setTextColor(0xFFFFFF);
        nameBox.setMaxLength(TradeMapMarkerNames.MAX_NAME_LENGTH);
        nameBox.setValue(draft);
        nameBox.setResponder(value -> draft = value);
        nameBox.setHint(text("name").withColor(0xFFFFFF));
        bindButton = addRenderableWidget(new AtlasButton(leftPos + BIND_X,topPos + BUTTON_Y,0,
            text("bind_compass"),() -> submit(UpdatePlayerTradeBeaconSettingsPacket.Operation.BIND_COMPASS)));
        var saveButton = addRenderableWidget(new AtlasButton(leftPos + SAVE_X,topPos + BUTTON_Y,18,
            text("save"),this::saveAndClose));
        bindButton.setTooltip(Tooltip.create(text("bind_compass")));
        saveButton.setTooltip(Tooltip.create(text("save")));
        setInitialFocus(nameBox);
        updateControls();
    }
    private void updateControls() {
        bindButton.active = menu.getSlot(0).getItem().is(Items.COMPASS) && menu.getSlot(0).getItem().getCount()==1;
    }
    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(ATLAS,leftPos + PANEL_X,topPos,0,0,PANEL_WIDTH,PANEL_HEIGHT,256,256);
        g.drawCenteredString(font,title,leftPos + WIDTH/2,topPos + 4,0xFFFFFF);
        // Use the vanilla inventory layout so ordinary clicks, hotbar keys and shift-click all work.
        g.blit(INVENTORY,leftPos,topPos + INVENTORY_BG_Y,0,126,WIDTH,96,256,256);
        g.drawString(font,Component.translatable("container.inventory"),leftPos + 8,topPos + INVENTORY_BG_Y + 3,
            0x404040,false);
    }
    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        updateControls();
        super.render(g,mouseX,mouseY,partialTick);
        renderTooltip(g,mouseX,mouseY);
        if (!menu.getSlot(0).hasItem() && mouseX >= leftPos + COMPASS_X - 1
            && mouseX < leftPos + COMPASS_X + 17 && mouseY >= topPos + COMPASS_Y - 1
            && mouseY < topPos + COMPASS_Y + 17)
            g.renderTooltip(font,text("compass_slot"),mouseX,mouseY);
    }
    private void submit(UpdatePlayerTradeBeaconSettingsPacket.Operation operation) {
        PacketDistributor.sendToServer(new UpdatePlayerTradeBeaconSettingsPacket(menu.containerId,
            menu.blockPos(),operation,draft));
    }
    private void saveAndClose() {
        submit(UpdatePlayerTradeBeaconSettingsPacket.Operation.SAVE_NAME);
        onClose();
    }
    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_KP_ENTER) { saveAndClose(); return true; }
        if (nameBox.isFocused() && key!=GLFW.GLFW_KEY_ESCAPE && key!=GLFW.GLFW_KEY_TAB)
            return nameBox.keyPressed(key,scanCode,modifiers);
        return super.keyPressed(key,scanCode,modifiers);
    }
    private static final class AtlasButton extends Button {
        private final int u;
        AtlasButton(int x, int y, int u, Component label, Runnable action) {
            super(x,y,BUTTON_SIZE,BUTTON_SIZE,label,button -> action.run(),DEFAULT_NARRATION);
            this.u = u;
        }
        @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.blit(ATLAS,getX(),getY(),u,78,BUTTON_SIZE,BUTTON_SIZE,256,256);
            if (!active) g.fill(getX(),getY(),getX()+width,getY()+height,0x88000000);
            else if (isHoveredOrFocused()) g.renderOutline(getX(),getY(),width,height,0xFFFFFFFF);
        }
    }
}
