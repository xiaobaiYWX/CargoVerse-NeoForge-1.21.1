package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.navigation.NavigationTarget;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class TradeMapInstrumentSelectionTest {
    private static final ResourceLocation DIMENSION = ResourceLocation.parse("minecraft:overworld");

    private static TradeMapStructureMarker marker(String id) {
        return new TradeMapStructureMarker(id, ResourceLocation.parse("minecraft:igloo"),
            ResourceLocation.parse("cargoverse:igloo"), id, new BlockPos(12, 80, 14),
            0, 0, 1, 1, new TradeMapDiscoveryInfo("", 0L), 0L);
    }

    @Test void eachInstrumentSelectionIsIndependentFromOtherInstrumentsAndHandbook() {
        var first = new TradeMapInstrumentSelection();
        var second = new TradeMapInstrumentSelection();
        var handbook = new TradeMapNavigationSession();
        var player = UUID.randomUUID();
        var known = marker("known");
        handbook.select(known, player);
        var updated = new AtomicReference<NavigationTarget>();
        var selected = marker("selected");
        first.select(selected, DIMENSION, updated::set);
        assertEquals(new NavigationTarget(DIMENSION, selected.position(), "selected"), updated.get());
        assertEquals(selected.reference(), first.reference(updated.get(), target -> fail("No scan after select")));
        assertNull(second.reference(null, target -> fail("No lookup without destination")));
        assertEquals(known.reference(), handbook.reference(player, ignored -> known));

        assertNull(first.reference(null, target -> fail("Clear must not scan")));
        assertEquals(known.reference(), handbook.reference(player, ignored -> known));
    }

    @Test void persistedSnapshotResolvesOnlyOncePerChangeIncludingUnknownMarkers() {
        var selection = new TradeMapInstrumentSelection();
        var marker = marker("Harbor");
        var target = new NavigationTarget(DIMENSION, marker.position(), marker.displayName());
        var calls = new AtomicInteger();
        for (int index = 0; index < 200; index++) {
            assertEquals(marker.reference(), selection.reference(target, ignored -> {
                calls.incrementAndGet();
                return marker.reference();
            }));
        }
        assertEquals(1, calls.get());
        var unknown = new NavigationTarget(DIMENSION, BlockPos.ZERO, "Unknown");
        for (int index = 0; index < 200; index++) assertNull(selection.reference(unknown, ignored -> {
            calls.incrementAndGet(); return null;
        }));
        assertEquals(2, calls.get());
    }
}
