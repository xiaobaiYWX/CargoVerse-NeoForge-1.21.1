package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.CargoBuilderMenu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class CargoBuilderScreen extends AbstractContainerScreen<CargoBuilderMenu> {
    public CargoBuilderScreen(CargoBuilderMenu m, Inventory i, Component title) {
        super(m, i, title);
        imageWidth = 256;
        imageHeight = 228;
        inventoryLabelY = 133;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(
                Button.builder(
                                Component.translatable("screen.cargoverse.builder.start"),
                                b ->
                                        minecraft.gameMode.handleInventoryButtonClick(
                                                menu.containerId, 0))
                        .bounds(leftPos + 180, topPos + 18, 68, 20)
                        .build());
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xffc6c6c6);
        g.renderOutline(x, y, imageWidth, imageHeight, 0xff373737);
        for (var slot : menu.slots) {
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xff555555);
            g.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xff8b8b8b);
        }
        var be = menu.builder;
        if (be != null) {
            g.drawString(
                    font,
                    Component.translatable("screen.cargoverse.builder.state." + be.status),
                    x + 31,
                    y + 20,
                    0xff303030,
                    false);
            int width =
                    be.duration <= 0
                            ? 0
                            : (int) Math.min(240, (long) be.progress * 240 / be.duration);
            g.fill(x + 8, y + 120, x + 248, y + 126, 0xff333333);
            g.fill(x + 8, y + 120, x + 8 + width, y + 126, 0xff4cc9b3);
            String text = be.duration > 0 ? (100L * be.progress / be.duration) + "%" : "";
            g.drawString(font, text, x + 185, y + 130, 0xff303030, false);
            g.drawString(
                    font,
                    Component.translatable("screen.cargoverse.builder.materials"),
                    x + 180,
                    y + 47,
                    0xff303030,
                    false);
            // The blueprint tooltip carries the recipe ID; material requirements use a compact menu
            // projection below.
            for (int i = 0; i < be.materialLines.size(); i++) {
                String line = be.materialLines.get(i);
                g.pose().pushPose();
                g.pose().translate(x + 180, y + 60 + i * 7, 0);
                g.pose().scale(.65f, .65f, 1);
                g.drawString(font, font.plainSubstrByWidth(line, 104), 0, 0, 0xff303030, false);
                g.pose().popPose();
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
        if (menu.builder != null
                && mx >= leftPos + 178
                && mx < leftPos + 250
                && my >= topPos + 45
                && my < topPos + 118)
            g.renderTooltip(
                    font,
                    menu.builder.materialLines.stream()
                            .map(Component::literal)
                            .map(
                                    c ->
                                            (net.minecraft.util.FormattedCharSequence)
                                                    c.getVisualOrderText())
                            .toList(),
                    mx,
                    my);
    }
}
