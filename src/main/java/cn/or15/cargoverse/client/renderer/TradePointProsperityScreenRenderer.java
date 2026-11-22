package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.TradePointProsperityPanelBlock;
import cn.or15.cargoverse.blockentity.TradePointProsperityPanelBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointProsperityPanelBlockEntity.Display;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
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
    private static final ResourceLocation SHARED = texture("shared");
    private static final ResourceLocation DEFAULT_BACKGROUND = texture("default");
    private static final Sprite BACKGROUND_REGION = new Sprite(0, 0, WIDTH, HEIGHT);
    private static final Map<ResourceLocation, ResourceLocation> BACKGROUNDS = Map.of(
        ResourceLocation.fromNamespaceAndPath("cargoverse", "aui"), texture("aui"),
        ResourceLocation.fromNamespaceAndPath("cargoverse", "spl"), texture("spl"),
        ResourceLocation.fromNamespaceAndPath("cargoverse", "dmc"), texture("dmc"),
        ResourceLocation.fromNamespaceAndPath("cargoverse", "vbs"), texture("vbs"),
        ResourceLocation.fromNamespaceAndPath("cargoverse", "bds"), texture("bds"),
        ResourceLocation.fromNamespaceAndPath("cargoverse", "hec"), texture("hec"),
        ResourceLocation.fromNamespaceAndPath("cargoverse", "rex"), texture("rex")
    );
    private static final List<Sprite> LEVEL_ICONS = List.of(
        new Sprite(1, 45, 58, 52), new Sprite(60, 45, 59, 52), new Sprite(120, 45, 59, 52),
        new Sprite(180, 45, 58, 52), new Sprite(1, 98, 58, 52), new Sprite(60, 98, 58, 52)
    );
    private static final List<Sprite> LEVEL_DIGITS = List.of(
        new Sprite(0, 0, 11, 17), new Sprite(12, 0, 11, 17), new Sprite(24, 0, 11, 17),
        new Sprite(36, 0, 11, 17), new Sprite(48, 0, 11, 17), new Sprite(60, 0, 11, 17)
    );
    // Each tube strip has a left end, a repeatable middle and a right end.
    private static final List<Sprite> UNLIT_TUBES = List.of(
        new Sprite(0, 18, 15, 26), new Sprite(16, 18, 14, 26), new Sprite(31, 18, 16, 26)
    );
    private static final List<Sprite> LIT_TUBES = List.of(
        new Sprite(48, 18, 15, 26), new Sprite(64, 18, 14, 26), new Sprite(79, 18, 16, 26)
    );
    private final Font font;

    public TradePointProsperityScreenRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override public void render(TradePointProsperityPanelBlockEntity panel, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        var state = panel.getBlockState();
        var size = panel.size();
        if (size == null || panel.getLevel() == null || !state.getValue(TradePointProsperityPanelBlock.CONTROLLER)) return;
        var facing = state.getValue(TradePointProsperityPanelBlock.FACING);
        if (!size.isLoaded(panel.getLevel(), panel.getBlockPos(), facing)) return;

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
        pose.translate(0.5, size.height(), 3.0 / 16 - 0.5 - 0.004);
        float scale = (float) size.width() / WIDTH;
        pose.scale(-scale, -scale, scale);

        var display = panel.display();
        var background = display.manufacturer() == null ? DEFAULT_BACKGROUND
            : BACKGROUNDS.getOrDefault(display.manufacturer(), DEFAULT_BACKGROUND);
        renderDisplay(display, background, pose, buffers);
        pose.popPose();
    }

    private void renderDisplay(Display display, ResourceLocation background, PoseStack pose, MultiBufferSource buffers) {
        blit(buffers.getBuffer(RenderType.text(background)), pose, 0, 0, 0, BACKGROUND_REGION, WIDTH, HEIGHT);

        var sprites = buffers.getBuffer(RenderType.text(SHARED));
        int litTubes = display.bound() ? (int) (display.progress() * TUBE_COUNT) : 0;
        for (int tube = 0; tube < TUBE_COUNT; tube++) {
            int variant = tube == 0 ? 0 : tube == TUBE_COUNT - 1 ? 2 : 1;
            int x = tube == 0 ? 97 : 98 + 14 * tube;
            Sprite sprite = (tube < litTubes ? LIT_TUBES : UNLIT_TUBES).get(variant);
            blit(sprites, pose, x, 81, -0.12F, sprite, 256, 256);
        }

        Component name = display.bound() ? Component.literal(display.name()) : Component.translatable(KEY + "unbound");
        if (!display.bound()) {
            center(name, 169, 51.5F, 116, 0.9F, pose, buffers);
            return;
        }

        int level = display.prosperity();
        int stage = Math.clamp(level, 0, LEVEL_ICONS.size() - 1);
        Sprite icon = LEVEL_ICONS.get(stage);
        blit(sprites, pose, (90 - icon.width()) / 2, 21, -0.12F, icon, 256, 256);
        if (level >= 0 && level < LEVEL_DIGITS.size()) {
            blit(sprites, pose, 51, 79, -0.12F, LEVEL_DIGITS.get(level), 256, 256);
        }
        if (level >= LEVEL_DIGITS.size()) {
            center(Component.literal(Integer.toString(level)), 59, 87, 19, 1.4F, pose, buffers);
        }
        Component stageName = Component.translatable(KEY + "stage." + stage);
        int stageWidth = 47;
        float stageScale = Math.min(0.8F, (stageWidth - 1.0F) / Math.max(1, font.width(stageName)));
        center(stageName, 45, 105, stageWidth, stageScale, pose, buffers);
        center(name, 169, 51.5F, 116, 0.9F, pose, buffers);
        long remaining = (long) Math.ceil(Math.max(0, display.nextRequirement() - display.experience()));
        Component progress = display.maxLevel() ? Component.translatable(KEY + "max_level_short")
            : Component.literal(remaining + " XP");
        center(progress, 170, 74, 47, 0.8F, pose, buffers);
    }

    private void center(Component text, float x, float y, int maxWidth, float scale,
                        PoseStack pose, MultiBufferSource buffers) {
        String value = text.getString();
        int limit = (int) (maxWidth / scale);
        if (font.width(value) > limit) {
            value = font.plainSubstrByWidth(value, limit - font.width("...")) + "...";
        }
        pose.pushPose();
        pose.translate(x, y, -0.24);
        pose.scale(scale, scale, scale);
        font.drawInBatch(value, -font.width(value) / 2.0F, -font.lineHeight / 2.0F, WHITE, false,
            pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void blit(VertexConsumer vertices, PoseStack pose, int x, int y, float z, Sprite sprite,
                             int textureWidth, int textureHeight) {
        var matrix = pose.last().pose();
        float u1 = (float) sprite.u() / textureWidth;
        float v1 = (float) sprite.v() / textureHeight;
        float u2 = (float) (sprite.u() + sprite.width()) / textureWidth;
        float v2 = (float) (sprite.v() + sprite.height()) / textureHeight;
        int right = x + sprite.width();
        int bottom = y + sprite.height();
        vertices.addVertex(matrix, x, y, z).setColor(-1).setUv(u1, v1).setLight(LightTexture.FULL_BRIGHT);
        vertices.addVertex(matrix, x, bottom, z).setColor(-1).setUv(u1, v2).setLight(LightTexture.FULL_BRIGHT);
        vertices.addVertex(matrix, right, bottom, z).setColor(-1).setUv(u2, v2).setLight(LightTexture.FULL_BRIGHT);
        vertices.addVertex(matrix, right, y, z).setColor(-1).setUv(u2, v1).setLight(LightTexture.FULL_BRIGHT);
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", "textures/gui/world_ui/prosperity_screen/" + name + ".png");
    }

    private record Sprite(int u, int v, int width, int height) {}

    @Override public AABB getRenderBoundingBox(TradePointProsperityPanelBlockEntity panel) {
        var pos = panel.getBlockPos();
        return panel.size() == null ? new AABB(pos)
            : new AABB(pos).minmax(new AABB(panel.size().upperRight(pos,
                panel.getBlockState().getValue(TradePointProsperityPanelBlock.FACING))));
    }

    @Override public int getViewDistance() {
        return 64;
    }
}
