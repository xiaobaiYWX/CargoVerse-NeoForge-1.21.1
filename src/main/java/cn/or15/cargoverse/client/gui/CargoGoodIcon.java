package cn.or15.cargoverse.client.gui;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.client.CargoGoodNames;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

import java.io.IOException;
import java.util.Optional;
import java.util.List;

/** Reusable CargoGood UI component: icon, transformed hit testing and deferred name tooltip. */
public final class CargoGoodIcon {
    private static final CargoGoodIconResolver RESOLVER = new CargoGoodIconResolver(CargoGoodIcon::loadTexture);
    public static final ResourceManagerReloadListener RELOAD_LISTENER = resources -> clearCache();

    private CargoGoodIcon() {}

    public static void clearCache() { RESOLVER.clear(); }

    /** Resolves a Cargo Good icon for use inside the shared icon-monitor instrument. */
    public static IconMonitor.Icon monitorIcon(String cargoGood) {
        CargoGoodIconResolver.Texture texture = RESOLVER
            .resolve(CargoGoodNames.icon(cargoGood))
            .orElse(new CargoGoodIconResolver.Texture(
                CargoGoodIconResolver.NONE, 32, 32));
        return new IconMonitor.Icon(texture.location(), texture.width(), texture.height());
    }

    /** Draw in the current GUI pose. Callers need no mouse conversion or tooltip bookkeeping. */
    public static void render(GuiGraphics graphics, String cargoGood,
                              int x, int y, int size) {
        if (size <= 0) return;
        renderTexture(graphics, CargoGoodNames.icon(cargoGood), x, y, size);
        var client = Minecraft.getInstance();
        var window = client.getWindow();
        double mouseX = client.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
        double mouseY = client.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
        if (client.screen != null
            && graphics.containsPointInScissor((int) Math.floor(mouseX), (int) Math.floor(mouseY))
            && isHovered(graphics.pose().last().pose(), x, y, size, mouseX, mouseY)) {
            // Vanilla renders this after the screen, outside local pose/scissor/tint scopes.
            client.screen.setTooltipForNextRenderPass(CargoGoodNames.name(cargoGood));
        }
    }

    public static void renderGrid(GuiGraphics graphics, List<String> cargoGoods,
                                  int x, int y, int width, int size, int gapX, int gapY) {
        if (cargoGoods == null || size <= 0 || width <= 0) return;
        int stepX = size + Math.max(0, gapX), stepY = size + Math.max(0, gapY);
        int columns = Math.max(1, (width + Math.max(0, gapX)) / stepX);
        for (int i = 0; i < cargoGoods.size(); i++) {
            render(graphics, cargoGoods.get(i), x + i % columns * stepX, y + i / columns * stepY, size);
        }
    }

    /** Draw the same CargoGood presentation on a world-facing UI canvas. */
    public static void render(WorldUiRenderContext context, String cargoGood,
                              SurfaceRect bounds, double outward) {
        if (bounds.width() <= 0.0D || bounds.height() <= 0.0D) return;
        var resolved = RESOLVER.resolve(CargoGoodNames.icon(cargoGood));
        if (resolved.isEmpty()) {
            context.drawText(net.minecraft.network.chat.Component.literal("?"),
                bounds.x() + bounds.width() * 0.32D,
                bounds.y() + bounds.height() * 0.18D,
                Math.max(0.5D, Math.min(bounds.width(), bounds.height()) / 12.0D),
                outward, CargoUiPalette.DEFAULT_TEXT);
            return;
        }
        var texture = resolved.get();
        double scale = Math.min(bounds.width() / texture.width(),
            bounds.height() / texture.height());
        double width = texture.width() * scale;
        double height = texture.height() * scale;
        context.drawTexture(texture.location(), new SurfaceRect(
            bounds.x() + (bounds.width() - width) * 0.5D,
            bounds.y() + (bounds.height() - height) * 0.5D,
            width, height), outward);
    }

    static boolean isHovered(Matrix4fc pose, int x, int y, int size, double mouseX, double mouseY) {
        if (size <= 0 || !Double.isFinite(mouseX) || !Double.isFinite(mouseY)
            || !Float.isFinite(pose.determinant()) || pose.determinant() == 0.0F) return false;
        Vector3f local = new Matrix4f(pose).invert().transformPosition(new Vector3f((float) mouseX, (float) mouseY, 0));
        return local.x >= x && local.x < x + size && local.y >= y && local.y < y + size;
    }

    private static void renderTexture(GuiGraphics graphics, ResourceLocation icon, int x, int y, int size) {
        var resolved = RESOLVER.resolve(icon);
        if (resolved.isEmpty()) {
            // A broken resource-pack override must not turn even the final fallback into a missing-texture tile.
            var font = Minecraft.getInstance().font;
            graphics.drawString(font, "?", x + (size - font.width("?")) / 2,
                y + (size - font.lineHeight) / 2,
                CargoUiPalette.DEFAULT_TEXT, false);
            return;
        }
        var texture = resolved.get();
        int sourceWidth = texture.width(), sourceHeight = texture.height();
        float scale = size / (float) Math.max(sourceWidth, sourceHeight);
        int drawWidth = Math.max(1, Math.round(sourceWidth * scale));
        int drawHeight = Math.max(1, Math.round(sourceHeight * scale));
        graphics.blit(texture.location(), x + (size - drawWidth) / 2, y + (size - drawHeight) / 2,
            drawWidth, drawHeight, 0.0F, 0.0F, sourceWidth, sourceHeight, sourceWidth, sourceHeight);
    }

    private static Optional<CargoGoodIconResolver.Texture> loadTexture(ResourceLocation location) {
        var resource = Minecraft.getInstance().getResourceManager().getResource(location);
        if (resource.isEmpty()) {
            CargoVerseMod.LOGGER.warn("Missing cargo UI icon {}; using fallback", location);
            return Optional.empty();
        }
        // Decode once, not every frame: validate PNG data and preserve resource-pack aspect ratios.
        try (var stream = resource.get().open(); var image = NativeImage.read(stream)) {
            return Optional.of(new CargoGoodIconResolver.Texture(location, image.getWidth(), image.getHeight()));
        } catch (IOException | RuntimeException exception) {
            CargoVerseMod.LOGGER.warn("Unable to read cargo UI icon {}; using fallback: {}", location, exception.toString());
            return Optional.empty();
        }
    }
}
