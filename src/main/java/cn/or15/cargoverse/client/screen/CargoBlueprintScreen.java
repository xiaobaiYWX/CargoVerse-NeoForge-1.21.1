package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.TransportLabelIcon;
import cn.or15.cargoverse.client.preview.CargoStructurePreview;
import cn.or15.cargoverse.manufacturing.builder.CargoBlueprintDetails;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;

/** Paper is read-only; all manufacturing information was resolved by the server. */
public final class CargoBlueprintScreen extends Screen {
    private static final ResourceLocation BACKGROUND =
            ResourceLocation.parse("cargoverse:textures/gui/cargo_blueprint.png");
    private final CargoBlueprintDetails details;
    private float scale;
    private int left, top;
    private Component tooltip;

    public CargoBlueprintScreen(CargoBlueprintDetails details) {
        super(Component.translatable("screen.cargoverse.blueprint.title"));
        this.details = details;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        scale = Math.min(1f, Math.min((width - 12) / 438f, (height - 12) / 372f));
        left = Math.round((width - 438 * scale) / 2);
        top = Math.round((height - 372 * scale) / 2);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g, mx, my, partial);
        super.render(g, mx, my, partial);
        tooltip = null;
        double x = (mx - left) / scale, y = (my - top) / scale;
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(scale, scale, 1);
        g.blit(BACKGROUND, 0, 0, 0, 0, 438, 372, 438, 372);
        g.pose().popPose();
        CargoStructurePreview.draw(
                g,
                font,
                details.preview(),
                left + Math.round(7 * scale),
                top + Math.round(13 * scale),
                Math.round(318 * scale),
                Math.round(220 * scale),
                0xffffffff,
                Component.translatable("screen.cargoverse.blueprint.preview_unavailable")
                        .getString(),
                1.3f,
                left + Math.round(12 * scale),
                top + Math.round(26 * scale),
                Math.round(318 * scale),
                Math.round(220 * scale));
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(scale, scale, 1);
        for (int i = 0; i < details.materials().size(); i++) {
            var material = details.materials().get(i);
            int rowY = 33 + i * 14;
            var id = ResourceLocation.tryParse(material.item());
            var item = id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
            String label = item.getHoverName().getString() + "×" + material.count();
            fit(g, label, 336, rowY, 94, 12, false);
            if (inside(x, y, 336, rowY, 94, 14)) tooltip = Component.literal(label);
        }
        var lines = font.split(Component.literal(details.description().replace("\\n", "\n")), 200);
        int visibleLines = Math.min(9, lines.size());
        for (int i = 0; i < visibleLines; i++) {
            if (i == visibleLines - 1 && lines.size() > visibleLines) {
                StringBuilder last = new StringBuilder();
                lines.get(i).accept((index, style, codePoint) -> {
                    last.appendCodePoint(codePoint);
                    return true;
                });
                String ellipsis = "…";
                String shortened = font.plainSubstrByWidth(last.toString(), 200 - font.width(ellipsis));
                g.drawString(font, shortened + ellipsis, 16, 276 + i * 9, 0xffffffff, false);
            } else {
                g.drawString(font, lines.get(i), 16, 276 + i * 9, 0xffffffff, false);
            }
        }
        fit(g, details.name(), 250, 270, 176, 16);
        if (inside(x, y, 246, 268, 184, 20)) tooltip = Component.literal(details.name());
        fit(
                g,
                Component.translatable("screen.cargoverse.blueprint.dispatch").getString(),
                249,
                303,
                22,
                20);
        fit(g, Integer.toString(details.dispatch()), 248, 330, 22, 16);
        row(
                g,
                "medium",
                Component.translatable("instrument.cargoverse.blueprint_medium." + details.medium())
                        .getString(),
                291);
        row(g, "capacity", details.capacity() + " U", 307);
        row(
                g,
                "mass",
                BigDecimal.valueOf(details.mass())
                                .setScale(1, java.math.RoundingMode.HALF_UP)
                                .stripTrailingZeros()
                                .toPlainString()
                        + " Kpg",
                323);
        fit(
                g,
                Component.translatable("screen.cargoverse.blueprint.abilities").getString(),
                276,
                342,
                46,
                16);
        int size = Math.min(16, Math.max(1, 100 / Math.max(1, details.abilities().size())));
        TransportLabelIcon.renderGrid(g, details.abilities(), 331, 340, 97, size, 0);
        g.pose().popPose();
        if (tooltip != null) g.renderTooltip(font, font.split(tooltip, 260), mx, my);
    }

    private void row(GuiGraphics g, String label, String value, int y) {
        fit(
                g,
                Component.translatable("screen.cargoverse.blueprint." + label).getString(),
                276,
                y,
                92,
                12);
        fit(g, value, 374, y, 52, 12);
    }

    private void fit(GuiGraphics g, String text, int x, int y, int width, int height) {
        fit(g, text, x, y, width, height, true);
    }

    private void fit(GuiGraphics g, String text, int x, int y, int width, int height, boolean centered) {
        float s = Math.min(1f, width / (float) Math.max(1, font.width(text)));
        g.pose().pushPose();
        g.pose().translate(x + (centered ? (width - font.width(text) * s) / 2 : 0), y + (height - 9 * s) / 2, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, text, 0, 0, 0xffffffff, false);
        g.pose().popPose();
    }

    private static boolean inside(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }
}
