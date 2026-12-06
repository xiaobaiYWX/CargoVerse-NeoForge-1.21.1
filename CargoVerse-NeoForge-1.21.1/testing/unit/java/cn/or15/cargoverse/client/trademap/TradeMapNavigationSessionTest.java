package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TradeMapNavigationSessionTest {
    private final ResourceLocation dimension = ResourceLocation.withDefaultNamespace("overworld");
    private final TradeMapNavigationSession session = new TradeMapNavigationSession();
    private final HashMap<TradeMapSelectableMarker.Reference, TradeMapSelectableMarker> markers = new HashMap<>();

    @Test
    void resolvesLatestMarkerWithoutDependingOnAMapView() {
        var original = point("Original");
        markers.put(original.reference(), original);
        session.select(original, dimension);
        assertEquals("Original", session.resolve(dimension, markers::get).name().getString());
        markers.put(original.reference(), point("Renamed"));
        assertEquals("Renamed", session.resolve(dimension, markers::get).name().getString());
        assertEquals("Renamed", session.refresh(dimension, markers.get(original.reference())).target().name());
        assertNull(session.refresh(dimension, markers.get(original.reference())));
        session.set(null);
        assertNull(session.resolve(dimension, markers::get));
    }

    @Test
    void restoredWaypointWorksBeforeMarkerCacheLoadsAndIsScopedToItsDimension() {
        var marker = point("Harbor");
        markers.put(marker.reference(), marker);
        var saved = session.select(marker, dimension);
        var rejoined = new TradeMapNavigationSession();
        rejoined.set(saved);
        markers.clear();
        assertEquals("Harbor", rejoined.resolve(dimension, markers::get).name().getString());
        assertEquals(2, rejoined.resolve(dimension, markers::get).prosperityLevel());
        assertNull(rejoined.resolve(ResourceLocation.withDefaultNamespace("the_nether"), markers::get));
        markers.put(marker.reference(), marker);
        assertEquals(marker.reference(), rejoined.reference(dimension));
    }

    @Test
    void distinguishesStructureAndTradePointIdsWhenReplacingDestination() {
        var point = point("Harbor");
        var structure = new TradeMapStructureMarker(point.instanceId(),
            ResourceLocation.parse("minecraft:igloo"), BlockPos.ZERO, 0, 0, 1, 1,
            new TradeMapDiscoveryInfo("", 0L), 0L);
        markers.put(point.reference(), point);
        markers.put(structure.reference(), structure);
        session.select(point, dimension);
        assertEquals(point.reference(), session.reference(dimension));
        assertEquals("Harbor", session.resolve(dimension, markers::get).name().getString());
        session.select(structure, dimension);
        assertEquals(structure.reference(), session.reference(dimension));
        var destination = session.resolve(dimension, markers::get);
        assertEquals("Igloo", destination.name().getString());
        assertEquals(structure.icon(), destination.markerIcon());
        assertEquals(structure.icon(), session.resolve(dimension, ignored -> null).markerIcon());
    }

    private static TradeMapTradePointMarker point(String name) {
        return new TradeMapTradePointMarker("same-id", ResourceLocation.parse("cargoverse:harbor"),
            name, 2, BlockPos.ZERO, 0, 0, 1, 1, List.of(), List.of(),
            new TradeMapDiscoveryInfo("", 0L), 0L);
    }

    @Test
    void clearingPersonalDestinationDoesNotDeleteTheMarkerOrInfoSelection() {
        var marker = point("Harbor");
        markers.put(marker.reference(), marker);
        var info = new TradeMapInfoSelectionState();
        info.select(marker);
        session.select(marker, dimension);

        session.set(null);
        assertNull(session.reference(dimension));
        assertNull(session.resolve(dimension, markers::get));
        assertSame(marker, markers.get(marker.reference()));
        assertEquals(marker.reference(), info.selected());

        session.select(marker, dimension);
        assertEquals(marker.reference(), session.reference(dimension));
    }
}
