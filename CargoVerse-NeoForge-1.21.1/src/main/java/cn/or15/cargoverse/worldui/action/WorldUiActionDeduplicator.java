package cn.or15.cargoverse.worldui.action;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Suppresses duplicated successful vanilla use packets within one server tick. */
final class WorldUiActionDeduplicator {
    private static final int MAX_ENTRIES = 4_096;
    private final Map<Key, Long> acceptedTicks = new HashMap<>();

    boolean wasAccepted(Key key, long gameTime) {
        Objects.requireNonNull(key, "key");
        return this.acceptedTicks.getOrDefault(key, Long.MIN_VALUE) == gameTime;
    }

    void markAccepted(Key key, long gameTime) {
        Objects.requireNonNull(key, "key");
        if (this.acceptedTicks.size() >= MAX_ENTRIES) prune(gameTime);
        this.acceptedTicks.put(key, gameTime);
    }

    private void prune(long gameTime) {
        Iterator<Long> values = this.acceptedTicks.values().iterator();
        while (values.hasNext()) {
            long tick = values.next();
            if (tick < gameTime) values.remove();
        }
        if (this.acceptedTicks.size() >= MAX_ENTRIES) this.acceptedTicks.clear();
    }

    record Key(UUID playerId, ResourceLocation dimensionId,
               BlockPos controllerPos, ResourceLocation actionId) {
        Key {
            Objects.requireNonNull(playerId, "playerId");
            Objects.requireNonNull(dimensionId, "dimensionId");
            Objects.requireNonNull(controllerPos, "controllerPos");
            Objects.requireNonNull(actionId, "actionId");
            controllerPos = controllerPos.immutable();
        }
    }
}
