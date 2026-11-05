package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.CargoUiPalette;
import cn.or15.cargoverse.menu.CargoBuilderMenu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Authored atlas: one blueprint slot, read-only recipe cards, progress and close control. */
public final class CargoBuilderScreen extends AbstractContainerScreen<CargoBuilderMenu> {
    private static final ResourceLocation ATLAS =
            ResourceLocation.parse("cargoverse:textures/gui/cargo_builder.png");

    public CargoBuilderScreen(CargoBuilderMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 227;
        imageHeight = 200;
        inventoryLabelY = -10000;
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(new CloseButton(leftPos + 198, topPos + 172));
    }

    /**
     * The atlas owns the face; the widget supplies focus, press feedback and vanilla click sound.
     */
    private final class CloseButton extends Button {
        private boolean pressed;

        CloseButton(int x, int y) {
            super(
                    x,
                    y,
                    27,
                    27,
                    Component.translatable("gui.done"),
                    button -> onClose(),
                    DEFAULT_NARRATION);
        }

        @Override
        public void onClick(double x, double y) {
            pressed = true;
        }

        @Override
        public void onRelease(double x, double y) {
            if (!pressed) return;
            pressed = false;
            if (clicked(x, y)) onPress();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int x, int y, float partial) {
            if (pressed) g.fill(getX(), getY(), getX() + width, getY() + height, 0x55000000);
            else if (isHoveredOrFocused())
                g.fill(getX(), getY(), getX() + width, getY() + height, 0x22FFFFFF);
            if (pressed || isHoveredOrFocused())
                g.renderOutline(getX(), getY(), width, height, CargoUiPalette.DEFAULT_TEXT);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos;
        g.blit(ATLAS, x, y, 0, 0, 227, 200, 227, 256);
        g.drawString(font, title, x + 5, y + 3, 0xffebd8b5, false);
        var be = menu.builder;
        String name = be == null || be.name.isBlank() ? "---" : be.name;
        g.drawString(font, font.plainSubstrByWidth(name, 137), x + 65, y + 29, 0xffebd8b5, false);
        if (be != null)
            g.drawString(
                    font,
                    font.plainSubstrByWidth(
                            Component.translatable("screen.cargoverse.builder.state." + be.status)
                                    .getString(),
                            211),
                    x + 6,
                    y + 53,
                    0xffebd8b5,
                    false);
        for (int i = 0; i < menu.rowCount(); i++) {
            int cx = x + 4 + (i % 5) * 43, cy = y + 67 + (i / 5) * 46;
            g.blit(ATLAS, cx, cy, 0, 216, 40, 31, 227, 256);
            var icon = menu.icon(i);
            if (!icon.isEmpty()) g.renderItem(icon, cx + 13, cy + 4);
            boolean enough = menu.stored(i) >= menu.required(i);
            g.blit(ATLAS, cx + 8, cy + 3, enough ? 202 : 214, 249, 7, 7, 227, 256);
            String amount = menu.stored(i) + "/" + menu.required(i);
            g.pose().pushPose();
            g.pose().translate(cx + 20, cy + 25, 0);
            g.pose().scale(0.65F, 0.65F, 1);
            g.drawString(
                    font,
                    amount,
                    -font.width(amount) / 2,
                    0,
                    enough ? 0xffb6dc79 : 0xffebd8b5,
                    false);
            g.pose().popPose();
        }
        int progress =
                be == null || be.duration <= 0
                        ? 0
                        : (int) Math.min(183, (long) be.progress * 183 / be.duration);
        if (progress > 0) g.blit(ATLAS, x + 8, y + 187, 0, 249, progress, 7, 227, 256);
        if (be != null && be.duration > 0)
            g.drawString(
                    font,
                    (100L * be.progress / be.duration) + "%",
                    x + 17,
                    y + 173,
                    0xff777777,
                    false);
    }

    @Override
    public void render(GuiGraphics g, int x, int y, float partial) {
        super.render(g, x, y, partial);
        renderTooltip(g, x, y);
        for (int i = 0; i < menu.rowCount(); i++) {
            int cx = leftPos + 4 + (i % 5) * 43, cy = topPos + 67 + (i / 5) * 46;
            if (x >= cx && x < cx + 40 && y >= cy && y < cy + 31) {
                var icon = menu.icon(i);
                g.renderComponentTooltip(
                        font,
                        java.util.List.of(
                                icon.getHoverName(),
                                Component.literal(menu.stored(i) + " / " + menu.required(i)),
                                Component.translatable("screen.cargoverse.builder.source_hint")),
                        x,
                        y);
            }
        }
        if (x >= leftPos + 29
                && x < leftPos + 49
                && y >= topPos + 23
                && y < topPos + 43
                && menu.slots.getFirst().getItem().isEmpty())
            g.renderTooltip(
                    font,
                    menu.builder != null && menu.builder.busy()
                            ? Component.literal(menu.builder.name)
                            : Component.translatable("screen.cargoverse.builder.blueprint_hint"),
                    x,
                    y);
    }
}
