package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.PlayerTradeBeaconMenu;
import cn.or15.cargoverse.menu.PlayerTerminalBindingMenu;
import cn.or15.cargoverse.network.BindPlayerTerminalPacket;
import java.util.ArrayList;
import java.util.List;
import cn.or15.cargoverse.network.UpdatePlayerTradeBeaconSettingsPacket;
import cn.or15.cargoverse.trademap.TradeMapMarkerNames;
import cn.or15.cargoverse.client.gui.CargoGuiButton;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** The beacon administration panel and nearby station list. */
public final class PlayerTradeBeaconSettingsScreen extends CargoMenuScreen<PlayerTradeBeaconMenu> {
    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath("cargoverse",
        "textures/gui/player_trade_beacon.png");
    private static final int PANEL_WIDTH = 174, PANEL_HEIGHT = 102;
    private static final int NAME_X = 16, NAME_Y = 26, NAME_WIDTH = 143;
    private static final int SAVE_X = 149, SAVE_Y = 78, BUTTON_SIZE = 18;
    private static final int STATIONS_X = PANEL_WIDTH, STATIONS_Y = 14;
    private static final int STATION_WIDTH = 93, STATION_HEIGHT = 18, STATION_STEP = 19, VISIBLE_STATIONS = 4;
    private static final int STATION_V = 102, CHECK_U = 93, CHECK_V = 110, CHECK_WIDTH = 12, CHECK_HEIGHT = 10;
    private EditBox nameBox;
    private String draft;
    private final List<StationButton> stationButtons = new ArrayList<>();
    private int stationScroll;

    public PlayerTradeBeaconSettingsScreen(PlayerTradeBeaconMenu menu, Inventory inventory, Component title) {
        super(menu,inventory,title);
        imageWidth = PANEL_WIDTH + STATION_WIDTH;
        imageHeight = PANEL_HEIGHT;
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
        var saveButton = addRenderableWidget(new AtlasButton(leftPos + SAVE_X, topPos + SAVE_Y,
            text("save"), this::saveAndExit));
        saveButton.setTooltip(Tooltip.create(text("save")));
        stationButtons.clear();
        for (int i = 0; i < VISIBLE_STATIONS; i++) stationButtons.add(addRenderableWidget(new StationButton(i)));
        setInitialFocus(nameBox);
        updateControls();
    }
    private int maxStationScroll() {
        return Math.max(0, menu.stations().size() - VISIBLE_STATIONS);
    }

    private void updateControls() {
        stationScroll = Math.clamp(stationScroll, 0, maxStationScroll());
        for (int i = 0; i < stationButtons.size(); i++) {
            var button = stationButtons.get(i);
            int index = stationScroll + i;
            button.station = index < menu.stations().size() ? menu.stations().get(index) : null;
            button.visible = button.station != null;
            button.setMessage(button.station == null ? Component.empty() : Component.literal(button.station.name()));
        }
    }
    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(ATLAS, leftPos, topPos, 0, 0, PANEL_WIDTH, PANEL_HEIGHT, 256, 256);
        g.drawCenteredString(font, title, leftPos + PANEL_WIDTH / 2, topPos + 4, 0x403022);
    }
    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        updateControls();
        super.render(g,mouseX,mouseY,partialTick);
    }

    @Override protected void saveAndExit() {
        PacketDistributor.sendToServer(new UpdatePlayerTradeBeaconSettingsPacket(menu.containerId, menu.blockPos(), draft));
        onClose();
    }
    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_KP_ENTER) { saveAndExit(); return true; }
        return super.keyPressed(key,scanCode,modifiers);
    }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        double x = mouseX - leftPos, y = mouseY - topPos;
        if (x >= STATIONS_X && x < STATIONS_X + STATION_WIDTH && y >= STATIONS_Y
            && y < STATIONS_Y + VISIBLE_STATIONS * STATION_STEP && dy != 0) {
            stationScroll = Math.clamp(stationScroll + (dy > 0 ? -1 : 1), 0, maxStationScroll());
            updateControls();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, dx, dy);
    }
    private final class StationButton extends CargoGuiButton {
        private PlayerTerminalBindingMenu.Station station;
        StationButton(int row) {
            super(leftPos + STATIONS_X, topPos + STATIONS_Y + row * STATION_STEP, STATION_WIDTH, STATION_HEIGHT,
                Component.empty(), button -> {});
            visible = false;
        }
        @Override public void onPress() {
            if (station != null) PacketDistributor.sendToServer(new BindPlayerTerminalPacket(menu.containerId,
                station.id().equals(menu.boundStation()) ? null : station.id()));
        }
        @Override protected void renderFace(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.blit(ATLAS, getX(), getY(), 0, STATION_V, STATION_WIDTH, STATION_HEIGHT, 256, 256);
            if (station != null) {
                String name = station.name();
                int available = STATION_WIDTH - 24;
                if (font.width(name) > available) name = font.plainSubstrByWidth(name, available - font.width("...")) + "...";
                g.drawString(font, name, getX() + 4, getY() + 5, 0x6B4B32, false);
                if (station.id().equals(menu.boundStation()))
                    g.blit(ATLAS, getX() + STATION_WIDTH - 15, getY() + 3, CHECK_U, CHECK_V, CHECK_WIDTH, CHECK_HEIGHT, 256, 256);
            }
        }
    }
    private static final class AtlasButton extends CargoGuiButton {
        AtlasButton(int x, int y, Component label, Runnable action) {
            super(x,y,BUTTON_SIZE,BUTTON_SIZE,label,button -> action.run());
        }
        @Override protected void renderFace(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            // The save icon is part of the background.
        }
    }
}
