package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.PlayerTradeBeaconMenu;
import cn.or15.cargoverse.menu.PlayerTerminalBindingMenu;
import cn.or15.cargoverse.network.BindPlayerTerminalPacket;
import java.util.ArrayList;
import java.util.List;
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
    private final List<StationButton> stationButtons = new ArrayList<>();
    private int stationScroll;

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
        bindButton = addRenderableWidget(new AtlasButton(leftPos + BIND_X,topPos + BUTTON_Y,
            text("bind_compass"),() -> submit(UpdatePlayerTradeBeaconSettingsPacket.Operation.BIND_COMPASS)));
        var saveButton = addRenderableWidget(new AtlasButton(leftPos + SAVE_X,topPos + BUTTON_Y,
            text("save"),this::saveAndClose));
        bindButton.setTooltip(Tooltip.create(text("bind_compass")));
        saveButton.setTooltip(Tooltip.create(text("save")));
        stationButtons.clear();
        for (int i = 0; i < VISIBLE_STATIONS; i++) stationButtons.add(addRenderableWidget(new StationButton(i)));
        setInitialFocus(nameBox);
        updateControls();
    }
    private void updateControls() {
        bindButton.active = menu.getSlot(0).getItem().is(Items.COMPASS) && menu.getSlot(0).getItem().getCount()==1;
        stationScroll = Math.clamp(stationScroll, 0, maxStationScroll(menu.stations().size()));
        for (int i = 0; i < stationButtons.size(); i++) {
            var button = stationButtons.get(i);
            int index = stationScroll + i;
            button.station = index < menu.stations().size() ? menu.stations().get(index) : null;
            button.visible = button.station != null;
            button.setMessage(button.station == null ? Component.empty() : Component.literal(button.station.name()));
        }
    }
    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(ATLAS,leftPos + PANEL_X,topPos,0,0,PANEL_WIDTH,PANEL_HEIGHT,256,256);
        g.drawCenteredString(font,title,leftPos + MAIN_X + MAIN_WIDTH/2,topPos + 4,0xFFFFFF);
        // Use the vanilla inventory layout so ordinary clicks, hotbar keys and shift-click all work.
        g.blit(INVENTORY,leftPos + MAIN_X,topPos + INVENTORY_BG_Y,0,126,MAIN_WIDTH,96,256,256);
        g.drawString(font,Component.translatable("container.inventory"),leftPos + MAIN_X + 8,topPos + INVENTORY_BG_Y + 3,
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
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        double x = mouseX - leftPos, y = mouseY - topPos;
        if (x >= STATIONS_X && x < STATIONS_X + STATION_WIDTH && y >= STATIONS_Y
            && y < STATIONS_Y + VISIBLE_STATIONS * STATION_STEP && dy != 0) {
            stationScroll = Math.clamp(stationScroll + (dy > 0 ? -1 : 1), 0, maxStationScroll(menu.stations().size()));
            updateControls();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, dx, dy);
    }
    private final class StationButton extends Button {
        private PlayerTerminalBindingMenu.Station station;
        StationButton(int row) {
            super(leftPos + STATIONS_X, topPos + STATIONS_Y + row * STATION_STEP, STATION_WIDTH, STATION_HEIGHT,
                Component.empty(), button -> {}, DEFAULT_NARRATION);
            visible = false;
        }
        @Override public void onPress() {
            if (station != null) PacketDistributor.sendToServer(new BindPlayerTerminalPacket(menu.containerId,
                station.id().equals(menu.boundStation()) ? null : station.id()));
        }
        @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.blit(ATLAS, getX(), getY(), STATION_U, STATION_V, STATION_WIDTH, STATION_HEIGHT, 256, 256);
            if (station != null) {
                String name = station.name();
                int available = STATION_WIDTH - 24;
                if (font.width(name) > available) name = font.plainSubstrByWidth(name, available - font.width("...")) + "...";
                g.drawString(font, name, getX() + 4, getY() + 5, 0x6B4B32, false);
                if (station.id().equals(menu.boundStation()))
                    g.blit(ATLAS, getX() + STATION_WIDTH - 13, getY() + 4, CHECK_U, CHECK_V, CHECK_WIDTH, CHECK_HEIGHT, 256, 256);
            }
            if (isHoveredOrFocused()) g.renderOutline(getX(), getY(), width, height, 0xFFE1C574);
        }
    }
    private static final class AtlasButton extends Button {
        private long pressedUntil;
        AtlasButton(int x, int y, Component label, Runnable action) {
            super(x,y,BUTTON_SIZE,BUTTON_SIZE,label,button -> action.run(),DEFAULT_NARRATION);
        }
        @Override public void onPress() { pressedUntil = net.minecraft.Util.getMillis() + 120; super.onPress(); }
        @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            // Both controls are already painted into the panel; only draw interaction feedback.
            if (!active) g.fill(getX(),getY(),getX()+width,getY()+height,0x88000000);
            else if (net.minecraft.Util.getMillis() < pressedUntil) g.fill(getX(),getY(),getX()+width,getY()+height,0x55000000);
            else if (isHoveredOrFocused()) g.renderOutline(getX(),getY(),width,height,0xFFFFFFFF);
        }
    }
}
