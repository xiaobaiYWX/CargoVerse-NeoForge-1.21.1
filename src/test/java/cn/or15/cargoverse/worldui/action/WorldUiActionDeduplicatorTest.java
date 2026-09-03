package cn.or15.cargoverse.worldui.action;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldUiActionDeduplicatorTest {
    @Test
    void onlySuppressesSamePlayerControlAndTick() {
        WorldUiActionDeduplicator deduplicator =
            new WorldUiActionDeduplicator();
        UUID player = UUID.randomUUID();
        var key = key(player, "load");
        assertFalse(deduplicator.wasAccepted(key, 40L));
        deduplicator.markAccepted(key, 40L);
        assertTrue(deduplicator.wasAccepted(key, 40L));
        assertFalse(deduplicator.wasAccepted(key, 41L));
        assertFalse(deduplicator.wasAccepted(key(player, "next"), 40L));
        assertFalse(deduplicator.wasAccepted(key(UUID.randomUUID(), "load"),
            40L));
    }

    private static WorldUiActionDeduplicator.Key key(UUID player,
                                                      String action) {
        return new WorldUiActionDeduplicator.Key(player,
            ResourceLocation.parse("minecraft:overworld"), BlockPos.ZERO,
            ResourceLocation.fromNamespaceAndPath("cargoverse", action));
    }
}
