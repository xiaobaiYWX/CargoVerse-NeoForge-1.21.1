package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoGuiButton;
import cn.or15.cargoverse.manufacturing.builder.CargoBlueprints;
import cn.or15.cargoverse.menu.CargoBlueprintPrinterMenu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class CargoBlueprintPrinterScreen extends CargoMenuScreen<CargoBlueprintPrinterMenu> {
    private static final ResourceLocation ATLAS =
            ResourceLocation.parse("cargoverse:textures/gui/cargo_blueprint_printer.png");
    private static final int VISIBLE_ROWS = 5;
    private static final int ROW_Y = 21;
    private static final int ROW_STEP = 22;
    private static final int INVENTORY_Y = 161;
    private int firstRow;
    private int catalogTop;

    public CargoBlueprintPrinterScreen(
            CargoBlueprintPrinterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 218;
        imageHeight = 252;
    }

    @Override
    protected void init() {
        super.init();
        catalogTop = Math.max(0, topPos);
        // On short windows, tuck the inventory over the blank left portion of the footer.
        if (height < imageHeight) topPos = height - imageHeight;
        rebuildButtons();
    }

    private void rebuildButtons() {
        clearWidgets();
        for (int row = 0; row < VISIBLE_ROWS && firstRow + row < menu.entries.size(); row++) {
            int index = firstRow + row;
            var entry = menu.entries.get(index);
            var blueprint = CargoBlueprints.create(entry.id());
            var name = Component.literal(entry.name());
            var button = new CargoGuiButton(leftPos + 27, catalogTop + ROW_Y + row * ROW_STEP,
                    18, 18, name,
                    b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index + 1)) {
                @Override
                protected void renderFace(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                    g.renderItem(blueprint, getX() + 1, getY() + 1);
                }
            };
            button.setTooltip(Tooltip.create(name));
            addRenderableWidget(button);
        }
        addRenderableWidget(CargoGuiButton.atlas(leftPos + 193, catalogTop + 138, 18, 18,
                Component.translatable("gui.done"), this::saveAndExit));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical != 0 && x >= leftPos && x < leftPos + imageWidth
                && y >= catalogTop + 15 && y < catalogTop + 132) {
            int next = Math.clamp(firstRow + (vertical > 0 ? -1 : 1),
                    0, Math.max(0, menu.entries.size() - VISIBLE_ROWS));
            if (next != firstRow) {
                firstRow = next;
                rebuildButtons();
            }
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(ATLAS, leftPos, catalogTop, 0, 0, imageWidth, INVENTORY_Y + 1, 256, 256);
        g.blit(ATLAS, leftPos, topPos + INVENTORY_Y, 0, INVENTORY_Y,
                176, imageHeight - INVENTORY_Y, 256, 256);

        g.drawString(font, title, leftPos + 6, catalogTop + 4, 0xff392717, false);
        for (int row = 0; row < VISIBLE_ROWS && firstRow + row < menu.entries.size(); row++) {
            String name = menu.entries.get(firstRow + row).name();
            int width = 126;
            if (font.width(name) > width)
                name = font.plainSubstrByWidth(name, width - font.width("...")) + "...";
            g.drawString(font, name, leftPos + 56, catalogTop + ROW_Y + 5 + row * ROW_STEP, 0xffffffff);
        }
        int count = menu.entries.size();
        if (count > VISIBLE_ROWS) {
            int trackHeight = 106;
            int thumbHeight = Math.max(8, trackHeight * VISIBLE_ROWS / count);
            int y = catalogTop + ROW_Y + (trackHeight - thumbHeight) * firstRow / (count - VISIBLE_ROWS);
            g.fill(leftPos + 207, y, leftPos + 210, y + thumbHeight, 0xffb79565);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
