package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.player.PlayerProfileDefinition;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.List;
import java.util.UUID;

/** Draws the cumulative shipping-permit stamps on the overview page. */
final class PlayerShippingProfileLicenseStampRenderer {
    private static final int TARGET_HEIGHT = 46;
    private static final float[] WORN_ALPHA_BY_RANK = {
        0.28F, 0.46F, 0.64F, 0.82F, 1.0F
    };
    private static final List<Stamp> STAMPS = List.of(
        stamp("S", 139, 140, 35, 38),
        stamp("M", 129, 142, 65, 36),
        stamp("L", 130, 151, 99, 39),
        stamp("X", 135, 145, 61, 63),
        stamp("XL", 139, 149, 92, 63)
    );

    private PlayerShippingProfileLicenseStampRenderer() {
    }

    static void render(PlayerShippingProfileContent.PageCanvas canvas,
                       PlayerShippingProfileViewData profile) {
        if (!profile.registered()) {
            return;
        }
        int currentRank = PlayerProfileDefinition.STANDARD_LEVELS.indexOf(
            profile.licenseLevel());
        if (currentRank < 0) {
            return;
        }
        for (int rank = 0; rank <= currentRank; rank++) {
            float alpha = rank == currentRank
                ? 1.0F : WORN_ALPHA_BY_RANK[rank];
            drawStamp(canvas, profile.playerId(), STAMPS.get(rank), rank,
                alpha);
        }
    }

    private static void drawStamp(
        PlayerShippingProfileContent.PageCanvas canvas, UUID playerId,
        Stamp stamp, int rank, float alpha) {
        int targetWidth = Math.round(
            stamp.sourceWidth() * (TARGET_HEIGHT / (float) stamp.sourceHeight()));
        int halfWidth = targetWidth / 2;
        int halfHeight = TARGET_HEIGHT / 2;
        var graphics = canvas.graphics();
        var pose = canvas.graphics().pose();
        pose.pushPose();
        try {
            pose.translate(canvas.screenX(stamp.centerX()),
                canvas.screenY(stamp.centerY()), 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(rotation(playerId, rank)));
            drawTintedTexture(graphics.pose().last().pose(), stamp.texture(),
                -halfWidth, -halfHeight, targetWidth - halfWidth,
                TARGET_HEIGHT - halfHeight, alpha);
        } finally {
            pose.popPose();
        }
    }

    private static void drawTintedTexture(Matrix4f pose,
                                          ResourceLocation texture,
                                          int left, int top,
                                          int right, int bottom,
                                          float alpha) {
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.enableBlend();
        BufferBuilder builder = Tesselator.getInstance().begin(
            VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        builder.addVertex(pose, left, top, 0.0F)
            .setUv(0.0F, 0.0F).setColor(1.0F, 1.0F, 1.0F, alpha);
        builder.addVertex(pose, left, bottom, 0.0F)
            .setUv(0.0F, 1.0F).setColor(1.0F, 1.0F, 1.0F, alpha);
        builder.addVertex(pose, right, bottom, 0.0F)
            .setUv(1.0F, 1.0F).setColor(1.0F, 1.0F, 1.0F, alpha);
        builder.addVertex(pose, right, top, 0.0F)
            .setUv(1.0F, 0.0F).setColor(1.0F, 1.0F, 1.0F, alpha);
        BufferUploader.drawWithShader(builder.buildOrThrow());
        RenderSystem.disableBlend();
    }

    private static float rotation(UUID playerId, int rank) {
        long value = playerId.getMostSignificantBits()
            ^ Long.rotateLeft(playerId.getLeastSignificantBits(), 19)
            ^ (0x9E3779B97F4A7C15L * (rank + 1L));
        value ^= value >>> 30;
        value *= 0xBF58476D1CE4E5B9L;
        value ^= value >>> 27;
        value *= 0x94D049BB133111EBL;
        value ^= value >>> 31;
        double unit = (value >>> 11) * 0x1.0p-53;
        return (float) (unit * 30.0D - 15.0D);
    }

    private static Stamp stamp(String level, int sourceWidth,
                               int sourceHeight, int centerX, int centerY) {
        return new Stamp(ResourceLocation.fromNamespaceAndPath(
            CargoVerseMod.MOD_ID,
            "textures/gui/player_shipping_profile/license_stamps/"
                + level.toLowerCase(java.util.Locale.ROOT) + ".png"),
            sourceWidth, sourceHeight, centerX, centerY);
    }

    private record Stamp(ResourceLocation texture, int sourceWidth,
                         int sourceHeight, int centerX, int centerY) {
    }
}
