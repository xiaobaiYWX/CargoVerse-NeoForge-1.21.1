package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TradeMapNavigationSessionTest {
    private final UUID player = UUID.randomUUID();
    private final TradeMapNavigationSession session = new TradeMapNavigationSession();
    private final HashMap<TradeMapSelectableMarker.Reference, TradeMapSelectableMarker> markers = new HashMap<>();

    @Test
    void resolvesLatestMarkerWithoutDependingOnAMapView() {
        var original = point("Original");
        markers.put(original.reference(), original);
        session.select(original, player);
        assertEquals("Original", session.resolve(player, markers::get).name().getString());
        markers.put(original.reference(), point("Renamed"));
        assertEquals("Renamed", session.resolve(player, markers::get).name().getString());
        session.clear();
        assertNull(session.resolve(player, markers::get));
    }

    @Test
    void switchingPlayerOrRemovingDestinationClearsTheSelection() {
        var marker = point("Harbor");
        markers.put(marker.reference(), marker);
        session.select(marker, player);
        assertNull(session.resolve(UUID.randomUUID(), markers::get));
        assertNull(session.resolve(player, markers::get));

        session.select(marker, player);
        markers.clear();
        assertNull(session.resolve(player, markers::get));
        markers.put(marker.reference(), marker);
        assertNull(session.resolve(player, markers::get));
    }

    @Test
    void distinguishesStructureAndTradePointIdsWhenReplacingDestination() {
        var point = point("Harbor");
        var structure = new TradeMapStructureMarker(point.instanceId(),
            ResourceLocation.parse("minecraft:igloo"), ResourceLocation.parse("cargoverse:igloo"),
            "Igloo", BlockPos.ZERO, 0, 0, 1, 1, new TradeMapDiscoveryInfo("", 0L), 0L);
        markers.put(point.reference(), point);
        markers.put(structure.reference(), structure);
        session.select(point, player);
        assertEquals(point.reference(), session.reference(player, markers::get));
        assertEquals("Harbor", session.resolve(player, markers::get).name().getString());
        session.select(structure, player);
        assertEquals(structure.reference(), session.reference(player, markers::get));
        var destination = session.resolve(player, markers::get);
        assertEquals("Igloo", destination.name().getString());
        assertEquals(structure.iconSet(), destination.structureIconSet());
        assertNull(session.reference(UUID.randomUUID(), markers::get));
        assertNull(session.reference(player, markers::get));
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
        session.select(marker, player);

        session.clear();
        session.clear();
        assertNull(session.reference(player, markers::get));
        assertNull(session.resolve(player, markers::get));
        assertSame(marker, markers.get(marker.reference()));
        assertEquals(marker.reference(), info.selected());

        session.select(marker, player);
        assertEquals(marker.reference(), session.reference(player, markers::get));
    }
}
