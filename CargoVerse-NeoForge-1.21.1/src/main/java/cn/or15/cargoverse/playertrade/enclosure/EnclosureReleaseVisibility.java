package cn.or15.cargoverse.playertrade.enclosure;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.level.Level;

/** Client-only presentation data written by an enclosure's block-entity update. */
public final class EnclosureReleaseVisibility {
    private static final Map<Level, Int2LongOpenHashMap> STAGED = new WeakHashMap<>();

    private EnclosureReleaseVisibility() {}

    public static void stage(Level level, int[] entityIds, long releaseTick) {
        if (entityIds.length == 0 || releaseTick <= level.getGameTime()) return;
        var staged = STAGED.computeIfAbsent(level, ignored -> new Int2LongOpenHashMap());
        for (int id : entityIds) staged.put(id, releaseTick);
    }

    public static boolean hidden(Level level, int entityId) {
        if (STAGED.isEmpty()) return false;
        var staged = STAGED.get(level);
        return staged != null && staged.get(entityId) > level.getGameTime();
    }

    public static void prune(Level level) {
        if (STAGED.isEmpty()) return;
        var staged = STAGED.get(level);
        if (staged == null) return;
        long now = level.getGameTime();
        staged.int2LongEntrySet().removeIf(entry -> entry.getLongValue() <= now);
        if (staged.isEmpty()) STAGED.remove(level);
    }
}
