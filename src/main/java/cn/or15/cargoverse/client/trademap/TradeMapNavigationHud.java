package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.CargoVerseMod;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector4f;

/** Projects the handbook's personal destination into the gameplay HUD. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class TradeMapNavigationHud {
    private static final int ICON_SIZE = 22;
    private static final int TEXT_GAP = 3;
    private static final int MARGIN = 4;
    private static final int MAX_NAME_WIDTH = 140;
    private static final float MIN_VIEW_DEPTH = 0.05F;
    private static Marker pending;

    private TradeMapNavigationHud() {
    }

    public static void capture(Minecraft client, Camera camera, Matrix4fc projection) {
        pending = null;

        if (client.player == null || client.level == null || client.screen != null
            || client.options.hideGui || !GogglesItem.isWearingGoggles(client.player)) return;
        var destination = TradeMapClient.navigationDestination();
        if (destination == null) return;

        Vec3 relative = Vec3.atCenterOf(destination.position()).subtract(camera.getPosition());
        var point = project(camera.rotation(), projection, relative);
        if (point != null) pending = new Marker(destination, point);
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        var marker = pending;
        pending = null;
        if (marker == null) return;
        var client = Minecraft.getInstance();
        var window = client.getWindow();
        float width = (float) (window.getWidth() / window.getGuiScale());
        float height = (float) (window.getHeight() / window.getGuiScale());
        draw(event.getGuiGraphics(), client.font, marker, width, height);
    }

    static ScreenPoint project(Quaternionf cameraRotation, Matrix4fc projection, Vec3 relative) {
        var clip = new Vector4f((float) relative.x, (float) relative.y, (float) relative.z, 1.0F);
        // The camera quaternion maps view axes to world axes.
        cameraRotation.conjugate(new Quaternionf()).transform(clip);
        if (!(clip.z <= -MIN_VIEW_DEPTH)) return null;
        projection.transform(clip);
        if (!(clip.w > 0.0F) || !Float.isFinite(clip.w)) return null;
        float x = clip.x / clip.w;
        float y = clip.y / clip.w;
        // Ignore the far plane so a waypoint stays visible outside the terrain draw distance.
        if (!(Math.abs(x) <= 1.0F && Math.abs(y) <= 1.0F)) return null;
        return new ScreenPoint((x + 1.0F) * 0.5F, (1.0F - y) * 0.5F);
    }

    private static void draw(GuiGraphics graphics, Font font, Marker marker, float width, float height) {
        int labelHeight = ICON_SIZE + TEXT_GAP + 2 * font.lineHeight + 1;
        if (width < ICON_SIZE + 2 * MARGIN || height < labelHeight + 2 * MARGIN) return;

        String name = marker.destination().name().getString();
        int availableNameWidth = Math.min(MAX_NAME_WIDTH, (int) width - 2 * MARGIN);
        if (font.width(name) > availableNameWidth) {
            String ellipsis = "...";
            name = font.plainSubstrByWidth(name, availableNameWidth - font.width(ellipsis)) + ellipsis;
        }
        String distance = TradeMapClient.navigationDistanceText(marker.destination());

        float x = clampCenterX(marker.point().x() * width, width, ICON_SIZE);
        float y = Mth.clamp(marker.point().y() * height - ICON_SIZE / 2.0F,
            MARGIN, height - MARGIN - labelHeight);

        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        TradeMapClient.renderNavigationDestinationIcon(graphics, marker.destination(), -ICON_SIZE / 2, 0, ICON_SIZE);
        pose.popPose();

        float textY = y + ICON_SIZE + TEXT_GAP;
        drawLabel(graphics, font, name, x, textY, width, 0xFFFFFFFF);
        drawLabel(graphics, font, distance, x, textY + font.lineHeight + 1, width, 0xFFE0E0E0);
    }

    private static void drawLabel(GuiGraphics graphics, Font font, String text, float x, float y,
                                  float viewportWidth, int color) {
        int textWidth = font.width(text);
        float centerX = clampCenterX(x, viewportWidth, textWidth);
        graphics.drawString(font, text, centerX - textWidth / 2.0F, y, color, true);
    }

    static float clampCenterX(float x, float viewportWidth, int contentWidth) {
        float sideMargin = Math.min(viewportWidth / 2.0F, MARGIN + contentWidth / 2.0F);
        return Mth.clamp(x, sideMargin, viewportWidth - sideMargin);
    }

    record ScreenPoint(float x, float y) {
    }

    private record Marker(TradeMapNavigationDestination destination, ScreenPoint point) {
    }
}
