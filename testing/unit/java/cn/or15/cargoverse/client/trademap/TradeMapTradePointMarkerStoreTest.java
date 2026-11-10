package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeMapTradePointMarkerStoreTest {
    @Test
    void persistsMarkersAndUpdatesProsperityFromTerminal(@TempDir Path directory) {
        BlockPos terminal = new BlockPos(120, 80, -45);
        TradeMapTradePointMarkerStore store =
            new TradeMapTradePointMarkerStore(directory);
        store.putAll(List.of(new TradeMapTradePointMarkersPacket.Entry(
            "trade-point-one",
            ResourceLocation.parse("minecraft:overworld"),
            ResourceLocation.parse("cargoverse:cloud_farm"),
            "Sky Harbor",
            2,
            terminal,
            100,
            -60,
            145,
            -20,
            List.of("cargoverse:agriculture/agriculture"),
            List.of("cargoverse:general_supplies/supplies"),
            new TradeMapDiscoveryInfo("Alice", 1_700_000_000_000L), "Cloud Industries"
        )));
        store.flush();

        TradeMapTradePointMarker reloaded =
            new TradeMapTradePointMarkerStore(directory).markers().iterator().next();
        assertEquals("trade-point-one", reloaded.instanceId());
        assertEquals("Sky Harbor", reloaded.displayName());
        assertEquals("Cloud Industries", reloaded.manufacturerName());
        assertEquals(2, reloaded.prosperityLevel());
        assertEquals(terminal, reloaded.position());
        assertEquals(ResourceLocation.parse("cargoverse:cloud_farm"),
            reloaded.structureId());
        assertEquals(List.of("cargoverse:agriculture/agriculture"), reloaded.consumedCargoGoods());
        assertEquals(List.of("cargoverse:general_supplies/supplies"), reloaded.outputCargoGoods());
        assertEquals("Alice", reloaded.discovery().playerName());
        assertEquals(1_700_000_000_000L, reloaded.discovery().discoveredAt());
        assertEquals(true, reloaded.lastVisitedAt() > 0L);
        assertEquals(100, reloaded.minX());
        assertEquals(-20, reloaded.maxZ());
        TradeMapTradePointMarkerStore reloadedStore =
            new TradeMapTradePointMarkerStore(directory);
        assertEquals(1, reloadedStore.markersInside(90, -50, 105, -40).size());
        assertEquals(0, reloadedStore.markersInside(500, 500, 600, 600).size());
    }

    @Test
    void clampsProsperityToSupportedIconRange(@TempDir Path directory) {
        TradeMapTradePointMarkerStore store =
            new TradeMapTradePointMarkerStore(directory);
        BlockPos terminal = BlockPos.ZERO;
        store.putAll(List.of(new TradeMapTradePointMarkersPacket.Entry(
            "trade-point-one",
            ResourceLocation.parse("minecraft:overworld"),
            ResourceLocation.parse("cargoverse:cloud_farm"),
            "Test",
            99,
            terminal,
            0,
            0,
            1,
            1,
            List.of(),
            List.of(),
            new TradeMapDiscoveryInfo("Alice", 1_700_000_000_000L)
        )));

        TradeMapTradePointMarker marker = store.markers().iterator().next();
        assertEquals(5, marker.prosperityLevel());
    }

    @Test
    void hidingKeepsNavigationAndCargoMatchesAcrossReload(@TempDir Path directory) {
        var entry = new TradeMapTradePointMarkersPacket.Entry("player-beacon",
            ResourceLocation.parse("minecraft:overworld"),
            ResourceLocation.parse("cargoverse:player_trade_point/00000000-0000-0000-0000-000000000001"),
            "Trade Beacon", -1, new BlockPos(30, 80, 40), 30, 40, 30, 40,
            List.of("cargoverse:ore"), List.of("cargoverse:tools"), new TradeMapDiscoveryInfo("", 0L));
        var store = new TradeMapTradePointMarkerStore(directory);
        store.putAll(List.of(entry));
        var navigation = new TradeMapNavigationSession();
        UUID player = UUID.randomUUID();
        navigation.select(store.find(entry.instanceId()), player);
        store.apply(List.of(), List.of(entry.instanceId()));
        assertEquals(0, store.markersInside(0, 0, 100, 100).size());
        assertEquals("Trade Beacon", navigation.resolve(player,
            ref -> store.find(ref.instanceId())).name().getString());
        assertEquals("player-beacon", TradeMapPotentialRoutes.select(Map.of("cargoverse:ore", 50L),
            store.markers(), Vec3.ZERO).getFirst().destinationId());
        store.flush();
        var reloaded = new TradeMapTradePointMarkerStore(directory);
        assertEquals(0, reloaded.markersInside(0, 0, 100, 100).size());
        assertEquals(List.of("cargoverse:ore"), reloaded.find(entry.instanceId()).consumedCargoGoods());
        reloaded.putAll(List.of(entry));
        assertEquals(1, reloaded.markersInside(0, 0, 100, 100).size());
    }

    @Test
    void playerSnapshotDoesNotHideNaturalTradePoints(@TempDir Path directory) {
        var store = new TradeMapTradePointMarkerStore(directory);
        var natural = new TradeMapTradePointMarkersPacket.Entry("natural",
            ResourceLocation.parse("minecraft:overworld"), ResourceLocation.parse("cargoverse:harbor"),
            "Harbor", 1, BlockPos.ZERO, 0, 0, 1, 1, List.of(), List.of(), null);
        var player = new TradeMapTradePointMarkersPacket.Entry("player",
            ResourceLocation.parse("minecraft:overworld"), ResourceLocation.parse("cargoverse:player_trade_point/test"),
            "Player", -1, BlockPos.ZERO, 0, 0, 1, 1, List.of(), List.of(), null);
        store.putAll(List.of(natural, player));
        store.apply(List.of(), List.of(), true);
        assertEquals(List.of(store.find("natural")), store.markersInside(-1, -1, 2, 2));
        assertEquals(2, store.markers().size());
    }
}
