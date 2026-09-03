package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/** Icon-monitor housing whose content is a real Minecraft item model. */
public final class ItemIconMonitor {
    private static final int NATIVE_WIDTH = 48;
    private static final int NATIVE_HEIGHT = 42;
    private static final double CONTENT_LAYER = 0.0003D;
    private final InstrumentInfo info;

    public ItemIconMonitor(InstrumentInfo info) {
        this.info = Objects.requireNonNull(info, "info");
    }

    public void render(WorldUiRenderContext context, ItemStack stack,
                       SurfaceRect bounds, double outward) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(bounds, "bounds");
        InstrumentLayout layout = InstrumentLayout.fit(bounds.x(), bounds.y(),
            bounds.width(), bounds.height(), NATIVE_WIDTH, NATIVE_HEIGHT);
        SurfaceRect monitor = layout.bounds(0, 0, NATIVE_WIDTH, NATIVE_HEIGHT);
        context.drawTexture(InstrumentTextures.resolve("icon_monitor", "monitor"),
            monitor, outward);
        if (stack != null && !stack.isEmpty()) {
            SurfaceRect viewport = layout.bounds(11, 11, 26, 20);
            context.drawItem(stack, viewport, outward + CONTENT_LAYER,
                InstrumentFlicker.light(System.nanoTime()));
        }
        InstrumentHoverFeedback.render(context, monitor, this.info);
    }
}
