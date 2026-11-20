package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoGuiButton;
import cn.or15.cargoverse.menu.CargoBlueprintPrinterMenu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Prototype selector: catalogue comes from the server, six entries per page. */
public final class CargoBlueprintPrinterScreen
        extends CargoMenuScreen<CargoBlueprintPrinterMenu> {
    private int page, selected;
    private Button printButton;

    public CargoBlueprintPrinterScreen(
            CargoBlueprintPrinterMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 350;
        imageHeight = 220;
        inventoryLabelY = 126;
    }

    @Override
    protected void init() {
        super.init();
        rebuild();
    }

    private void rebuild() {
        clearWidgets();
        for (int row = 0; row < 6; row++) {
            int index = page * 6 + row;
            if (index >= menu.entries.size()) break;
            var entry = menu.entries.get(index);
            addRenderableWidget(
                    new CargoGuiButton(leftPos + 180, topPos + 23 + row * 18, 162, 18,
                                    Component.literal(font.plainSubstrByWidth(entry.name(), 145)),
                                    b -> {
                                        selected = index;
                                        rebuild();
                                    }) {
                        @Override protected void renderFace(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
                            super.renderFace(graphics, mouseX, mouseY, partialTick);
                            if (selected == index)
                                graphics.renderOutline(getX(), getY(), getWidth(), getHeight(), 0xFFFFD36A);
                        }
                    });
        }
        addRenderableWidget(
                new CargoGuiButton(leftPos + 180, topPos + 137, 30, 20,
                                Component.literal("<"),
                                b -> {
                                    page = Math.max(0, page - 1);
                                    rebuild();
                                }));
        addRenderableWidget(
                new CargoGuiButton(leftPos + 312, topPos + 137, 30, 20,
                                Component.literal(">"),
                                b -> {
                                    page =
                                            Math.min(
                                                    Math.max(0, (menu.entries.size() - 1) / 6),
                                                    page + 1);
                                    rebuild();
                                }));
        printButton =
                addRenderableWidget(
                        new CargoGuiButton(leftPos + 8, topPos + 67, 154, 20,
                                        Component.translatable(
                                                "screen.cargoverse.blueprint_printer.print"),
                                        b ->
                                                minecraft.gameMode.handleInventoryButtonClick(
                                                        menu.containerId, selected + 1)));
        updatePrintButton();
    }

    private void updatePrintButton() {
        printButton.active =
                selected < menu.entries.size()
                        && menu.getSlot(0).getItem().isEmpty();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updatePrintButton();
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + 350, y + 220, 0xffc6c6c6);
        g.renderOutline(x, y, 350, 220, 0xff373737);
        for (var slot : menu.slots) {
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xff555555);
            g.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xff8b8b8b);
        }
        g.drawString(
                font,
                Component.translatable("screen.cargoverse.blueprint_printer.blank"),
                x + 50,
                y + 37,
                0xff303030,
                false);
        g.drawString(
                font,
                Component.translatable("screen.cargoverse.blueprint_printer.prototype"),
                x + 8,
                y + 99,
                0xff555555,
                false);
        if (selected < menu.entries.size())
            g.drawString(
                    font,
                    font.plainSubstrByWidth(menu.entries.get(selected).name(), 154),
                    x + 8,
                    y + 88,
                    0xff303030,
                    false);
        g.drawString(
                font,
                (page + 1) + "/" + Math.max(1, (menu.entries.size() + 5) / 6),
                x + 241,
                y + 143,
                0xff303030,
                false);
    }

    @Override
    public void render(GuiGraphics g, int x, int y, float partial) {
        super.render(g, x, y, partial);
        renderTooltip(g, x, y);
    }
}
