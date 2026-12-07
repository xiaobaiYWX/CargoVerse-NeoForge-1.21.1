package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.client.CargoPdaTarget;
import cn.or15.cargoverse.client.ItemCargoNames;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.client.gui.instrument.IconMonitor;
import cn.or15.cargoverse.client.gui.instrument.MonitorIconTextures;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.HumanoidArm;

/** Draws the PDA's first-person grip and the four numbered screens in model space. */
public final class CargoPdaDisplay {
    private static final String LANG = "screen.cargoverse.cargo_pda.";
    private static final float MODEL_UNIT = 1.0F / 16.0F;
    private static final float SCREEN_LIFT = .02F;
    private static final int TEXT = 0xFFE7E7E7;
    private static final CargoPdaText TITLE = new CargoPdaText();
    private static final CargoPdaText CARGO_NAME = new CargoPdaText();
    private static final CargoPdaText OWNER = new CargoPdaText();
    private static long displayedContainer = -1;
    private static String iconKey = "";
    private static IconMonitor.Icon iconSource;

    private CargoPdaDisplay() {}

    public static void render(PoseStack pose, MultiBufferSource buffers, int light, boolean leftHand) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player != null && !player.isInvisible()
            && minecraft.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer) {
            var arm = leftHand ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
            drawHand(pose, buffers, light, player, renderer, arm);
            if (arm == player.getMainArm() && player.getOffhandItem().isEmpty()) {
                drawHand(pose, buffers, light, player, renderer, arm.getOpposite());
            }
        }

        var view = CargoPdaTarget.currentView();
        long now = Util.getMillis();
        long container = view == null ? -1 : view.id();
        if (displayedContainer != container) {
            displayedContainer = container;
            TITLE.restart(now);
            CARGO_NAME.restart(now);
            OWNER.restart(now);
        }
        Font font = minecraft.font;
        String title = view == null ? Component.translatable(LANG + "standby").getString() : view.name();

        // Face 1 is on the hinged strip, with its own rotation origin in the export.
        pose.pushPose();
        pose.translate(9.875F * MODEL_UNIT, 10.67466F * MODEL_UNIT, 10.24284F * MODEL_UNIT);
        pose.mulPose(Axis.XP.rotationDegrees(-22.5F));
        pose.translate(-9.875F * MODEL_UNIT, -10.67466F * MODEL_UNIT, -10.24284F * MODEL_UNIT);
        drawText(TITLE, font, pose, buffers, title, 8, 11.04966F, 11.49284F, 8.5F, 1.2F,
            view == null ? 0xFFB7C1BF : 0xFFFFD17A, now);
        pose.popPose();

        if (view == null) return;
        boolean hasIcon = !view.good().equals("none");
        String name = (!hasIcon && view.cargoName().equals(Component.empty())
            ? Component.translatable(LANG + "empty")
            : ItemCargoNames.name(view.good(), view.cargoName())).getString();

        // Face 2 holds the icon and amount, face 3 its name, and face 4 the owner.
        if (hasIcon) drawIcon(pose, buffers, view.good());
        float quantityScale = .7F / font.lineHeight;
        float quantityWidth = Math.min(quantityScale, 2.35F / Math.max(1, font.width(view.quantity())));
        drawLine(font, pose, buffers, view.quantity(), 11.25F, 9.75F, 7.1F, quantityWidth, quantityScale, TEXT);
        drawText(CARGO_NAME, font, pose, buffers, name, 6.375F, 9.75F, 7.5F, 5.85F, 1.15F, TEXT, now);
        drawText(OWNER, font, pose, buffers, view.owner(),
            7.875F, 9.75F, 5.5F, 8.75F, 1.15F, 0xFF81D5FA, now);
    }

    private static void drawHand(PoseStack pose, MultiBufferSource buffers, int light,
                                 LocalPlayer player, PlayerRenderer renderer, HumanoidArm arm) {
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        pose.pushPose();
        // The fist meets the underside of its side rail. The item model's X axis is reversed on screen.
        pose.translate((8.0F - side * 5.7F) * MODEL_UNIT, 7.65F * MODEL_UNIT, 5.2F * MODEL_UNIT);
        pose.mulPose(Axis.YP.rotationDegrees(side * 29.0F));
        pose.mulPose(Axis.XP.rotationDegrees(68.0F));
        // Recenter the vanilla arm on its wrist so both skin models use the same grip point.
        pose.translate(side * (slim ? 5.5F : 6.0F) * MODEL_UNIT, -12.0F * MODEL_UNIT, 0);
        if (arm == HumanoidArm.RIGHT) {
            renderer.renderRightHand(pose, buffers, light, player);
        } else {
            renderer.renderLeftHand(pose, buffers, light, player);
        }
        pose.popPose();
    }

    private static void drawText(CargoPdaText line, Font font, PoseStack pose, MultiBufferSource buffers, String text,
                                 float x, float y, float z, float width, float height, int color, long now) {
        float scale = height / font.lineHeight;
        pose.pushPose();
        positionText(pose, x, y, z, scale, scale);
        line.draw(font, pose.last().pose(), buffers, text, width / scale, color, now);
        pose.popPose();
    }

    private static void drawLine(Font font, PoseStack pose, MultiBufferSource buffers, String text,
                                 float x, float y, float z, float scaleX, float scaleY, int color) {
        pose.pushPose();
        positionText(pose, x, y, z, scaleX, scaleY);
        font.drawInBatch(text, -font.width(text) / 2.0F, -font.lineHeight / 2.0F, color, false,
            pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void positionText(PoseStack pose, float x, float y, float z, float scaleX, float scaleY) {
        pose.translate(x * MODEL_UNIT, (y + SCREEN_LIFT) * MODEL_UNIT, z * MODEL_UNIT);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.scale(-scaleX * MODEL_UNIT, scaleY * MODEL_UNIT, 1);
    }

    private static void drawIcon(PoseStack pose, MultiBufferSource buffers, String key) {
        if (!key.equals(iconKey)) {
            iconSource = ItemCargoIcon.monitorIcon(key);
            iconKey = key;
        }
        var image = MonitorIconTextures.resolve(iconSource);
        if (image == null) return;

        float right = 10.4F * MODEL_UNIT, left = 12.1F * MODEL_UNIT;
        float top = 9.2F * MODEL_UNIT, bottom = 7.5F * MODEL_UNIT;
        float y = (9.75F + SCREEN_LIFT) * MODEL_UNIT;
        var matrix = pose.last().pose();
        var vertices = buffers.getBuffer(RenderType.text(image.texture()));
        vertices.addVertex(matrix, left, y, top).setColor(-1).setUv(0, 0).setLight(LightTexture.FULL_BRIGHT);
        vertices.addVertex(matrix, left, y, bottom).setColor(-1).setUv(0, 1).setLight(LightTexture.FULL_BRIGHT);
        vertices.addVertex(matrix, right, y, bottom).setColor(-1).setUv(1, 1).setLight(LightTexture.FULL_BRIGHT);
        vertices.addVertex(matrix, right, y, top).setColor(-1).setUv(1, 0).setLight(LightTexture.FULL_BRIGHT);
    }
}
