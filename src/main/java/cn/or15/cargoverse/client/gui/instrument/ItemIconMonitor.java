package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/** Item convenience adapter; shares the monitor's flat-image rendering rather than world model geometry. */
public final class ItemIconMonitor {
    private final IconMonitor monitor;

    public ItemIconMonitor(InstrumentInfo info) {
        this.monitor = new IconMonitor(Objects.requireNonNull(info, "info"));
    }

    public void render(WorldUiRenderContext context, ItemStack stack,
                       SurfaceRect bounds, double outward) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(bounds, "bounds");
        if(stack==null || stack.isEmpty()) monitor.renderEmpty(context,bounds,outward);
        else monitor.render(context,IconMonitor.Icon.content(new MonitorIconSource.Item(stack)),bounds,outward);
    }
}
