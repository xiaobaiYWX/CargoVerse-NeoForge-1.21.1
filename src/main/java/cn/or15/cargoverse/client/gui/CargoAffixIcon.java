package cn.or15.cargoverse.client.gui;

import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Shared cargo-affix icon source for screens and world-facing icon monitors. */
public final class CargoAffixIcon {
    private static final Map<String, Size> SIZES = Map.ofEntries(
        Map.entry("time_limit", new Size(16, 21)),
        Map.entry("moisture_proof", new Size(32, 32)),
        Map.entry("cold_proof", new Size(32, 32)),
        Map.entry("keep_upright", new Size(21, 22)),
        Map.entry("fragile", new Size(18, 25)),
        Map.entry("cold_chain", new Size(30, 27)),
        Map.entry("height_limit", new Size(27, 26)),
        Map.entry("light_sensitive", new Size(24, 26)),
        Map.entry("radioactive", new Size(32, 32)),
        Map.entry("flammable", new Size(30, 30))
    );

    public static Optional<IconMonitor.Icon> monitorIcon(String affixId) {
        String path = path(affixId);
        Size size = SIZES.get(path);
        if (size == null) return Optional.empty();
        return Optional.of(new IconMonitor.Icon(texture(path),
            size.width(), size.height()));
    }

    public static ResourceLocation texture(String affixId) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse",
            "textures/block/decal/warning_" + path(affixId) + ".png");
    }

    /** Draws one affix icon with its deferred screen tooltip. */
    public static void render(GuiGraphics graphics, String affixId,
                              Component tooltip, int x, int y, int size) {
        if (size <= 0) return;
        Optional<IconMonitor.Icon> resolved = monitorIcon(affixId);
        if (resolved.isEmpty()) return;
        IconMonitor.Icon icon = resolved.get();
        float scale = size / (float) Math.max(icon.width(), icon.height());
        int width = Math.max(1, Math.round(icon.width() * scale));
        int height = Math.max(1, Math.round(icon.height() * scale));
        graphics.blit(icon.texture(), x + (size - width) / 2,
            y + (size - height) / 2, width, height, 0.0F, 0.0F,
            icon.width(), icon.height(), icon.width(), icon.height());
        showTooltipWhenHovered(graphics, tooltip, x, y, size);
    }

    public static void renderGrid(GuiGraphics graphics, List<String> affixIds,
                                  List<Component> tooltips, int x, int y,
                                  int width, int size, int gap) {
        if (affixIds == null || size <= 0 || width <= 0) return;
        int step = size + Math.max(0, gap);
        int columns = Math.max(1, (width + Math.max(0, gap)) / step);
        for (int index = 0; index < affixIds.size(); index++) {
            Component tooltip = tooltips != null && index < tooltips.size()
                ? tooltips.get(index) : Component.literal(affixIds.get(index));
            render(graphics, affixIds.get(index), tooltip,
                x + index % columns * step, y + index / columns * step,
                size);
        }
    }

    private static void showTooltipWhenHovered(GuiGraphics graphics,
                                                Component tooltip, int x,
                                                int y, int size) {
        Minecraft client = Minecraft.getInstance();
        var window = client.getWindow();
        double mouseX = client.mouseHandler.xpos()
            * window.getGuiScaledWidth() / window.getScreenWidth();
        double mouseY = client.mouseHandler.ypos()
            * window.getGuiScaledHeight() / window.getScreenHeight();
        if (client.screen != null
            && graphics.containsPointInScissor((int) Math.floor(mouseX),
                (int) Math.floor(mouseY))
            && ItemCargoIcon.isHovered(graphics.pose().last().pose(), x, y,
                size, mouseX, mouseY)) {
            client.screen.setTooltipForNextRenderPass(tooltip);
        }
    }

    private static String path(String id) {
        if (id == null) return "";
        int separator = id.indexOf(':');
        return separator >= 0 ? id.substring(separator + 1) : id;
    }

    private record Size(int width, int height) {
    }

    private CargoAffixIcon() {
    }
}
