package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoGuiButton;
import cn.or15.cargoverse.menu.NaturalTradePointBindingMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class NaturalTradePointBindingScreen extends CargoMenuScreen<NaturalTradePointBindingMenu> {
    private static final int VISIBLE = 7;
    private static final int STRIP_WIDTH = 15;
    private static final int ROW_WIDTH = 89;
    private static final int ROW_HEIGHT = 18;
    private static final int ROW_STEP = 20;
    private final StationButton[] buttons = new StationButton[VISIBLE];
    private int scroll;
    private int lastSelection;

    public NaturalTradePointBindingScreen(NaturalTradePointBindingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = STRIP_WIDTH + ROW_WIDTH;
        imageHeight = (VISIBLE - 1) * ROW_STEP + ROW_HEIGHT;
    }

    @Override protected void init() {
        super.init();
        for (int i = 0; i < VISIBLE; i++) buttons[i] = addRenderableWidget(new StationButton(i));
        updateRows();
    }

    private int rowCount() { return menu.stations().size() + (menu.selectedButton() < 0 ? 1 : 0); }

    private void updateRows() {
        lastSelection = menu.selectedButton();
        scroll = Math.clamp(scroll, 0, Math.max(0, rowCount() - VISIBLE));
        int clearRow = lastSelection < 0 ? 1 : 0;
        for (int i = 0; i < buttons.length; i++) {
            var button = buttons[i];
            int row = scroll + i - clearRow;
            button.visible = row < menu.stations().size();
            if (!button.visible) continue;
            button.selection = row + 1;
            if (row < 0) {
                button.setMessage(text("unbind"));
                button.setTooltip(null);
            } else {
                var station = menu.stations().get(row);
                button.setMessage(Component.literal(station.name()));
                button.setTooltip(Tooltip.create(text("station", station.name(), station.id(),
                    (int) Math.ceil(Math.sqrt(station.distanceSquared())))));
            }
        }
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (lastSelection != menu.selectedButton()) updateRows();
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TradePointInformationCabinetAdminScreen.ATLAS, leftPos, topPos, 0, 119, STRIP_WIDTH, 137, 256, 256);
        if (rowCount() == 0) {
            g.drawString(font, text("empty"), leftPos + STRIP_WIDTH + 4, topPos + 5, 0xFFFFFFFF, false);
        } else if (rowCount() > VISIBLE) {
            int thumbHeight = Math.max(8, 126 * VISIBLE / rowCount());
            int y = topPos + 5 + (126 - thumbHeight) * scroll / (rowCount() - VISIBLE);
            g.fill(leftPos + 6, y, leftPos + 9, y + thumbHeight, 0xFF8E582A);
        }
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        if (dy != 0 && mouseX >= leftPos && mouseX < leftPos + imageWidth
            && mouseY >= topPos && mouseY < topPos + imageHeight) {
            scroll += dy > 0 ? -1 : 1;
            updateRows();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, dx, dy);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("screen.cargoverse.natural_trade_point_binding." + key, args);
    }

    private final class StationButton extends CargoGuiButton {
        private int selection;
        private int pressedSelection;

        StationButton(int row) {
            super(leftPos + STRIP_WIDTH, topPos + row * ROW_STEP, ROW_WIDTH, ROW_HEIGHT, Component.empty(), b -> {});
        }

        @Override public void onClick(double mouseX, double mouseY) {
            pressedSelection = selection;
            super.onClick(mouseX, mouseY);
        }

        @Override public void onRelease(double mouseX, double mouseY) {
            if (pressedSelection == selection) super.onRelease(mouseX, mouseY);
        }

        @Override public void onPress() {
            int request = selection == menu.selectedButton() ? NaturalTradePointBindingMenu.UNBIND : selection;
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, request);
        }

        @Override protected void renderFace(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            var atlas = TradePointInformationCabinetAdminScreen.ATLAS;
            g.blit(atlas, getX(), getY(), 15, 238, ROW_WIDTH, ROW_HEIGHT, 256, 256);
            String name = getMessage().getString();
            int available = ROW_WIDTH - 21;
            if (font.width(name) > available)
                name = font.plainSubstrByWidth(name, available - font.width("...")) + "...";
            g.drawString(font, name, getX() + 4, getY() + 5, 0xFF6B4B32, false);
            if (selection == menu.selectedButton())
                g.blit(atlas, getX() + 74, getY() + 4, 107, 242, 12, 10, 256, 256);
        }
    }
}
