package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.blockentity.TradePointCommodityPanelBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointCommodityPanelBlockEntity.Display;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
import cn.or15.cargoverse.client.ItemCargoNames;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.client.gui.instrument.MonitorIconTextures;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

public final class TradePointCommodityScreenRenderer implements BlockEntityRenderer<TradePointCommodityPanelBlockEntity> {
    private static final int WIDTH = 128;
    private static final int HEIGHT = 192;
    private static final int SCROLL_TICKS = 12;
    private static final float ATLAS_SIZE = 256;
    private static final int INK = 0xFF35221A;
    private static final int LIGHT_INK = 0xFFF7EDDA;
    private static final String KEY = "world_ui.cargoverse.commodity_screen.";
    private static final ResourceLocation BASE = texture("base");
    private static final ResourceLocation MANUFACTURERS = texture("manufacturers");
    private static final int INDEPENDENT = 1;
    private static final Map<ResourceLocation, Integer> HEADER_CELLS = Map.of(
        manufacturer("aui"), 0, manufacturer("vbs"), 2, manufacturer("spl"), 3, manufacturer("rex"), 4,
        manufacturer("hri"), 5, manufacturer("hec"), 6, manufacturer("dmc"), 7, manufacturer("bds"), 8
    );

    private final Font font;

    public TradePointCommodityScreenRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override public void render(TradePointCommodityPanelBlockEntity panel, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        if (!TradePointScreenSurface.begin(panel, pose, WIDTH)) return;
        var slide = panel.slide();
        int advance = HEIGHT;
        if (slide != null) {
            float elapsed = panel.getLevel().getGameTime() - slide.startTick() + partialTick;
            float t = Math.clamp(elapsed / SCROLL_TICKS, 0F, 1F);
            advance = Math.round(HEIGHT * t * t * (3 - 2 * t));
            if (advance < HEIGHT) renderPage(slide.previous(), -advance, pose, buffers);
        }
        if (advance > 0) renderPage(panel.display(), HEIGHT - advance, pose, buffers);
        pose.popPose();
    }

    private void renderPage(Display display, int offset, PoseStack pose, MultiBufferSource buffers) {
        sprite(BASE, buffers, pose, 0, offset, 0, 0, 0, WIDTH, HEIGHT);

        var manufacturer = display.manufacturer();
        int cell = manufacturer == null ? INDEPENDENT : HEADER_CELLS.getOrDefault(manufacturer, INDEPENDENT);
        sprite(MANUFACTURERS, buffers, pose, 4, 1 + offset, -0.12F,
            cell % 2 * 121, cell / 2 * 48, 120, 47);

        var offer = display.offer();
        if (offer == null) {
            Component message = Component.translatable(KEY + (display.bound() ? "no_offers" : "unbound"));
            center(message, 94, offset, 104, fitScale(message, 104, 1.25F), INK, pose, buffers);
        } else {
            String key = offer.cargoGood().toString();
            renderIcon(key, offset, pose, buffers);
            // These overlays are closer to the viewer than the icon, including at the corners.
            sprite(BASE, buffers, pose, 91, 48 + offset, -0.24F, 224, offer.acquisition() ? 89 : 0, 32,
                offer.acquisition() ? 35 : 34);
            sprite(BASE, buffers, pose, 5, 117 + offset, -0.24F, 138, offer.acquisition() ? 159 : 69, 118, 19);

            center(ItemCargoNames.name(key), 144, offset, 104, 1.25F, INK, pose, buffers);
            Component price = Component.translatable(KEY + "price", offer.price());
            center(price, 168, offset, 106, fitScale(price, 106, 2.2F), LIGHT_INK, pose, buffers);
            center(Component.translatable(KEY + "unit." + CargoSelectors.kind(key).id()),
                181, offset, 106, 1F, LIGHT_INK, pose, buffers);
        }
    }

    private static void renderIcon(String key, int offset, PoseStack pose, MultiBufferSource buffers) {
        int y = 54 + offset;
        int size = 78;
        if (y >= HEIGHT || y + size <= 0) return;
        var icon = MonitorIconTextures.resolve(ItemCargoIcon.monitorIcon(key));
        if (icon == null) return;
        clippedQuad(icon.texture(), buffers, pose, (WIDTH - size) / 2, y, -0.12F, size, size,
            (float) icon.u() / icon.textureWidth(), (float) icon.v() / icon.textureHeight(),
            (float) (icon.u() + icon.width()) / icon.textureWidth(),
            (float) (icon.v() + icon.height()) / icon.textureHeight());
    }

    private float fitScale(Component text, int width, float preferredScale) {
        return Math.min(preferredScale, (width - 1.0F) / Math.max(1, font.width(text)));
    }

    private void center(Component text, int y, int offset, int maxWidth, float scale, int color,
                        PoseStack pose, MultiBufferSource buffers) {
        y += offset;
        if (offset != 0) {
            buffers = new TradePointScreenGlyphClip(buffers, -y / scale, (HEIGHT - y) / scale);
        }
        TradePointScreenSurface.centeredText(font, text, WIDTH / 2.0F, y, -0.36F,
            maxWidth, scale, color, pose, buffers);
    }

    private static void sprite(ResourceLocation texture, MultiBufferSource buffers, PoseStack pose,
                               int x, int y, float z, int u, int v, int width, int height) {
        clippedQuad(texture, buffers, pose, x, y, z, width, height,
            u / ATLAS_SIZE, v / ATLAS_SIZE, (u + width) / ATLAS_SIZE, (v + height) / ATLAS_SIZE);
    }

    private static void clippedQuad(ResourceLocation texture, MultiBufferSource buffers, PoseStack pose,
                                    int x, int y, float z, int width, int height,
                                    float u1, float v1, float u2, float v2) {
        int top = Math.max(0, y);
        int bottom = Math.min(HEIGHT, y + height);
        if (bottom <= top) return;
        TradePointScreenSurface.quad(buffers.getBuffer(RenderType.text(texture)), pose, x, top, z, width, bottom - top,
            u1, Mth.lerp((top - y) / (float) height, v1, v2),
            u2, Mth.lerp((bottom - y) / (float) height, v1, v2));
    }

    private static ResourceLocation manufacturer(String name) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", name);
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/world_ui/commodity_screen/" + name + ".png");
    }

    @Override public AABB getRenderBoundingBox(TradePointCommodityPanelBlockEntity panel) {
        return TradePointScreenSurface.bounds(panel);
    }

    @Override public int getViewDistance() {
        return 64;
    }
}
