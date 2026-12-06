package cn.or15.cargoverse.worldui.action;

import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Server action registry. Definitions contain action ids, never executable client callbacks. */
public final class WorldUiActionRegistry {
    public static final WorldUiActionRegistry GLOBAL = new WorldUiActionRegistry();

    private final Map<ResourceLocation, WorldUiActionHandler> handlers = new LinkedHashMap<>();

    public synchronized void register(ResourceLocation id, WorldUiActionHandler handler) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(handler, "handler");
        if (this.handlers.putIfAbsent(id, handler) != null) {
            throw new IllegalArgumentException("Duplicate World UI action: " + id);
        }
    }

    public WorldUiActionResult execute(WorldUiActionContext context) {
        WorldUiActionHandler handler;
        synchronized (this) {
            handler = this.handlers.get(context.resolvedHit().region().actionId());
        }
        if (handler == null) {
            return WorldUiActionResult.rejected();
        }
        return Objects.requireNonNull(handler.execute(context), "World UI action result");
    }
}
