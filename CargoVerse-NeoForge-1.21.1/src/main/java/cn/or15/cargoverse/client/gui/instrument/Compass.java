package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Fixed housing and red pointer with a world-aligned cardinal card, resolved to whole degrees. */
public final class Compass {
    public static final int NATIVE_WIDTH = 128;
    public static final int NATIVE_HEIGHT = 122;

    private static final ResourceLocation DIAL = InstrumentTextures.resolve("compass", "compass_dial");
    private static final ResourceLocation CARD = InstrumentTextures.resolve("compass", "compass_pointer");
    private static final int CARD_SIZE = 101;
    private static final double CENTER_X = 64.0D;
    private static final double CENTER_Y = 61.0D;
    private static final double CARD_PIVOT = CARD_SIZE * 0.5D;
    private static final double CARD_LAYER_OFFSET = 0.0002D;

    private final InstrumentInfo info;

    public Compass() {
        this(InstrumentInfo.localized("compass"));
    }

    public Compass(InstrumentInfo info) {
        this.info = Objects.requireNonNull(info, "info");
    }

    public void render(GuiGraphics graphics, int x, int y, int width, int height) {
        render(graphics, Orientation.NORTH_UP, x, y, width, height);
    }

    /** The caller supplies world-space axes, never a Sable object or an arbitrary meter value. */
    public void render(GuiGraphics graphics, Orientation orientation,
                       int x, int y, int width, int height) {
        Objects.requireNonNull(graphics, "graphics");
        Objects.requireNonNull(orientation, "orientation");
        if (width <= 0 || height <= 0) return;
        InstrumentLayout layout = InstrumentLayout.fit(x, y, width, height,
            NATIVE_WIDTH, NATIVE_HEIGHT);
        RenderSystem.enableBlend();
        layout.drawGuiTexture(graphics, DIAL, 0, 0, NATIVE_WIDTH, NATIVE_HEIGHT,
            NATIVE_WIDTH, NATIVE_HEIGHT);
        layout.drawGuiTextureRotatedAround(graphics, CARD,
            CENTER_X - CARD_PIVOT, CENTER_Y - CARD_PIVOT, CARD_SIZE, CARD_SIZE,
            CENTER_X, CENTER_Y, orientation.cardDegrees(), 1.0D);
    }

    public void render(WorldUiRenderContext context, SurfaceRect bounds, double outward) {
        render(context, Orientation.NORTH_UP, bounds, outward);
    }

    public void render(WorldUiRenderContext context, Orientation orientation,
                       SurfaceRect bounds, double outward) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(orientation, "orientation");
        Objects.requireNonNull(bounds, "bounds");
        InstrumentLayout layout = InstrumentLayout.fit(bounds.x(), bounds.y(),
            bounds.width(), bounds.height(), NATIVE_WIDTH, NATIVE_HEIGHT);
        context.drawTexture(DIAL, layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), outward);
        context.drawTextureRotatedAround(CARD, layout.bounds(
            CENTER_X - CARD_PIVOT, CENTER_Y - CARD_PIVOT, CARD_SIZE, CARD_SIZE),
            layout.x() + CENTER_X * layout.scale(),
            layout.y() + CENTER_Y * layout.scale(), orientation.cardDegrees(),
            outward + CARD_LAYER_OFFSET);
        InstrumentHoverFeedback.render(context,
            layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT), this.info);
    }

    /**
     * Required input: world-space right and forward directions of the virtual horizontal compass.
     * The caller resolves these directions. Both must be finite and nonzero; north is -Z and
     * east is +X. The forward direction preserves the bearing when right becomes vertical.
     */
    public record Orientation(Vec3 right, Vec3 forward) {
        public static final Orientation NORTH_UP =
            new Orientation(new Vec3(1, 0, 0), new Vec3(0, 0, -1));

        public Orientation {
            requireDirection(right, "right");
            requireDirection(forward, "forward");
        }

        int cardDegrees() {
            // Prefer the horizontal right axis; at a rolled singularity use the forward axis.
            double degrees = this.right.horizontalDistanceSqr() >= 1.0e-8D
                ? Math.toDegrees(Math.atan2(-this.right.z, this.right.x))
                : Math.toDegrees(Math.atan2(-this.forward.x, -this.forward.z));
            return (int) Math.round(degrees);
        }

        private static void requireDirection(Vec3 direction, String name) {
            Objects.requireNonNull(direction, name);
            if (!Double.isFinite(direction.x) || !Double.isFinite(direction.y)
                || !Double.isFinite(direction.z) || direction.lengthSqr() < 1.0e-8D) {
                throw new IllegalArgumentException(name + " must be a finite, nonzero direction");
            }
        }
    }
}
