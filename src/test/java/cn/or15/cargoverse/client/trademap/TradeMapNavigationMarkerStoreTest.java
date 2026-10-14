package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.network.TradeMapNavigationMarkersPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class TradeMapNavigationMarkerStoreTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void updatesRemovalsAndPersistenceUseOneStableMarkerId() {
        ResourceLocation dimension = ResourceLocation.withDefaultNamespace("overworld");
        TradeMapNavigationMarkersPacket.Entry first =
            new TradeMapNavigationMarkersPacket.Entry("beacon-1", dimension,
                "North Gate", new BlockPos(10, 80, -4));
        TradeMapNavigationMarkerStore store =
            new TradeMapNavigationMarkerStore(this.temporaryDirectory);
        store.apply(List.of(first), List.of(), true);
        store.flush();

        TradeMapNavigationMarkerStore reloaded =
            new TradeMapNavigationMarkerStore(this.temporaryDirectory);
        assertEquals(1, reloaded.markers().size());
        TradeMapNavigationMarker marker = reloaded.markers().iterator().next();
        assertEquals("North Gate", marker.displayName());
        assertEquals(first.position(), marker.position());
        assertEquals(List.of(marker), reloaded.markersInside(0, -10, 20, 10));

        reloaded.apply(List.of(), List.of("beacon-1"), false);
        assertEquals(marker, reloaded.find("beacon-1"));
        var navigation = new TradeMapNavigationSession();
        var player = java.util.UUID.randomUUID();
        navigation.select(marker, player);
        assertEquals("North Gate", navigation.resolve(player,
            ref -> reloaded.find(ref.instanceId())).name().getString());
        assertTrue(reloaded.markersInside(0, -10, 20, 10).isEmpty());
        reloaded.flush();
        var hidden = new TradeMapNavigationMarkerStore(this.temporaryDirectory);
        assertEquals(marker, hidden.find("beacon-1"));
        assertTrue(hidden.markersInside(0, -10, 20, 10).isEmpty());
        hidden.apply(List.of(first), List.of(), false);
        assertEquals(1, hidden.markersInside(0, -10, 20, 10).size());
    }

    @Test
    void symmetricArtworkLayoutAlwaysLeavesRoomForTheName() {
        TradeMapMarkerAssets.NavigationLabelLayout layout =
            TradeMapMarkerAssets.navigationLabelLayout(101);
        assertTrue(Math.abs(layout.leftExtensionWidth()
            - layout.rightExtensionWidth()) <= 1);
        assertTrue(layout.contentWidth() >= 101
            + TradeMapMarkerAssets.NAVIGATION_TEXT_PADDING * 2);
    }

    @Test
    void fullSnapshotPreservesPreviouslyLearnedMarkers() {
        ResourceLocation dimension = ResourceLocation.withDefaultNamespace("overworld");
        TradeMapNavigationMarkerStore store =
            new TradeMapNavigationMarkerStore(this.temporaryDirectory);
        store.apply(List.of(new TradeMapNavigationMarkersPacket.Entry("old", dimension,
            "Old Beacon", BlockPos.ZERO)), List.of(), false);
        store.apply(List.of(new TradeMapNavigationMarkersPacket.Entry("new", dimension,
            "New Beacon", BlockPos.ZERO)), List.of(), true);

        assertEquals(2, store.markers().size());
        assertTrue(store.markers().stream()
            .anyMatch(marker -> marker.markerId().equals("old")));
        assertTrue(store.markers().stream()
            .anyMatch(marker -> marker.markerId().equals("new")));
        assertEquals(List.of(store.find("new")), store.markersInside(-1, -1, 1, 1));
    }
}
