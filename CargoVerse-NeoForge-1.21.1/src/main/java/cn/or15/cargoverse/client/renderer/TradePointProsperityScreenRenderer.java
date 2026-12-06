package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.blockentity.TradePointProsperityPanelBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointProsperityPanelBlockEntity.Display;
import cn.or15.cargoverse.client.gui.ProsperityArtwork;
import cn.or15.cargoverse.client.gui.ProsperityArtwork.Region;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

public final class TradePointProsperityScreenRenderer implements BlockEntityRenderer<TradePointProsperityPanelBlockEntity> {
    private static final int WIDTH = 256;
    private static final int HEIGHT = 128;
    private static final int TUBE_COUNT = 10;
    private static final int WHITE = 0xFFF7EDDA;
    private static final String KEY = "world_ui.cargoverse.prosperity_screen.";
    private static final ResourceLocation SCREEN_WIDGETS = texture("backgrounds_default");
    private static final Background DEFAULT_BACKGROUND = new Background(SCREEN_WIDGETS, 0);
    private static final Map<ResourceLocation, Background> BACKGROUNDS = Map.of(
        manufacturer("aui"), background("aui", 0),
        manufacturer("spl"), background("aui", HEIGHT),
        manufacturer("dmc"), background("dmc", 0),
        manufacturer("vbs"), background("dmc", HEIGHT),
        manufacturer("bds"), background("bds", 0),
        manufacturer("hec"), background("bds", HEIGHT),
        manufacturer("hri"), background("hri", 0),
        manufacturer("rex"), background("hri", HEIGHT)
    );
    private static final List<Region> LEVEL_DIGITS = List.of(
        new Region(0, 128, 11, 17), new Region(12, 128, 11, 17), new Region(24, 128, 11, 17),
        new Region(36, 128, 11, 17), new Region(48, 128, 11, 17), new Region(60, 128, 11, 17)
    );
    // Each tube strip has a left end, a repeatable middle and a right end.
    private static final List<Region> UNLIT_TUBES = List.of(
        new Region(0, 146, 15, 26), new Region(16, 146, 14, 26), new Region(31, 146, 16, 26)
    );
    private static final List<Region> LIT_TUBES = List.of(
        new Region(48, 146, 15, 26), new Region(64, 146, 14, 26), new Region(79, 146, 16, 26)
    );
    private final Font font;

    public TradePointProsperityScreenRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override public void render(TradePointProsperityPanelBlockEntity panel, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        if (!TradePointScreenSurface.begin(panel, pose, WIDTH)) return;

        var display = panel.display();
        var background = display.manufacturer() == null ? DEFAULT_BACKGROUND
            : BACKGROUNDS.getOrDefault(display.manufacturer(), DEFAULT_BACKGROUND);
        renderDisplay(display, background, pose, buffers);
        pose.popPose();
    }

    private void renderDisplay(Display display, Background background, PoseStack pose, MultiBufferSource buffers) {
        blit(buffers.getBuffer(RenderType.text(background.texture())), pose, 0, 0, 0,
            background.region(), ProsperityArtwork.ATLAS_SIZE, ProsperityArtwork.ATLAS_SIZE);

        var sprites = buffers.getBuffer(RenderType.text(SCREEN_WIDGETS));
        int atlasSize = ProsperityArtwork.ATLAS_SIZE;
        int litTubes = display.bound() ? (int) (display.progress() * TUBE_COUNT) : 0;
        for (int tube = 0; tube < TUBE_COUNT; tube++) {
            int variant = tube == 0 ? 0 : tube == TUBE_COUNT - 1 ? 2 : 1;
            int x = tube == 0 ? 97 : 98 + 14 * tube;
            Region sprite = (tube < litTubes ? LIT_TUBES : UNLIT_TUBES).get(variant);
            blit(sprites, pose, x, 81, -0.12F, sprite, atlasSize, atlasSize);
        }

        Component name = display.bound() ? Component.literal(display.name()) : Component.translatable(KEY + "unbound");
        if (!display.bound()) {
            center(name, 169, 51.5F, 116, 0.9F, pose, buffers);
            return;
        }

        int level = display.prosperity();
        int stage = Math.clamp(level, 0, ProsperityArtwork.LEVEL_COUNT - 1);
        var icon = ProsperityArtwork.level(stage);
        blit(buffers.getBuffer(RenderType.text(ProsperityArtwork.ATLAS)), pose,
            (90 - icon.width()) / 2, 21, -0.12F, icon, atlasSize, atlasSize);
        if (level >= 0 && level < LEVEL_DIGITS.size()) {
            blit(buffers.getBuffer(RenderType.text(SCREEN_WIDGETS)), pose, 51, 79, -0.12F, LEVEL_DIGITS.get(level), atlasSize, atlasSize);
        }
        if (level >= LEVEL_DIGITS.size()) {
            center(Component.literal(Integer.toString(level)), 59, 87, 19, 1.4F, pose, buffers);
        }
        Component stageName = Component.translatable(KEY + "stage." + stage);
        int stageWidth = 47;
        float stageScale = Math.min(0.8F, (stageWidth - 1.0F) / Math.max(1, font.width(stageName)));
        center(stageName, 45, 105, stageWidth, stageScale, pose, buffers);
        center(name, 169, 51.5F, 116, 0.9F, pose, buffers);
        Component progress = display.maxLevel() ? Component.translatable(KEY + "max_level_short")
            : display.hasSupply() ? Component.literal((int) Math.floor(display.progress() * 100) + "%")
                : Component.literal("---");
        center(progress, 170, 74, 47, 0.8F, pose, buffers);
    }

    private void center(Component text, float x, float y, int maxWidth, float scale,
                        PoseStack pose, MultiBufferSource buffers) {
        TradePointScreenSurface.centeredText(font, text, x, y, -0.24F, maxWidth, scale, WHITE, pose, buffers);
    }

    private static void blit(VertexConsumer vertices, PoseStack pose, int x, int y, float z, Region sprite,
                             int textureWidth, int textureHeight) {
        float u1 = (float) sprite.u() / textureWidth;
        float v1 = (float) sprite.v() / textureHeight;
        float u2 = (float) (sprite.u() + sprite.width()) / textureWidth;
        float v2 = (float) (sprite.v() + sprite.height()) / textureHeight;
        TradePointScreenSurface.quad(vertices, pose, x, y, z, sprite.width(), sprite.height(), u1, v1, u2, v2);
    }

    private static Background background(String page, int v) {
        return new Background(texture("backgrounds_" + page), v);
    }

    private static ResourceLocation manufacturer(String id) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", id);
    }

    private record Background(ResourceLocation texture, Region region) {
        private Background(ResourceLocation texture, int v) {
            this(texture, new Region(0, v, WIDTH, HEIGHT));
        }
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/world_ui/prosperity_screen/" + name + ".png");
    }

    @Override public AABB getRenderBoundingBox(TradePointProsperityPanelBlockEntity panel) {
        return TradePointScreenSurface.bounds(panel);
    }

    @Override public int getViewDistance() {
        return 64;
    }
}
