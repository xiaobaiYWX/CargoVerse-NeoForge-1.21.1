package cn.or15.cargoverse.trademap.marker;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class TradeMapSharedMarkerSavedDataTest {
    @Test
    void firstStructureDiscovererRemainsAuthoritative() {
        TradeMapSharedMarkerSavedData data = new TradeMapSharedMarkerSavedData();
        var first = structure("Alice", 100L);
        var second = structure("Bob", 200L);

        assertTrue(data.discoverStructure(first).created());
        var repeated = data.discoverStructure(second);

        assertFalse(repeated.created());
        assertEquals("Alice", repeated.marker().discovery().playerName());
        assertEquals(100L, repeated.marker().discovery().discoveredAt());
        assertEquals(1, data.structures().size());
    }

    @Test
    void firstTradePointDiscovererRemainsAuthoritative() {
        TradeMapSharedMarkerSavedData data = new TradeMapSharedMarkerSavedData();
        var first = data.discoverTradePoint("trade-point", "Alice", 100L);
        var repeated = data.discoverTradePoint("trade-point", "Bob", 200L);

        assertEquals("Alice", first.playerName());
        assertEquals("Alice", repeated.playerName());
        assertEquals(100L, repeated.discoveredAt());
    }

    @Test
    void navigationMarkersAreUpdatedAndRemovedByStableId() {
        TradeMapSharedMarkerSavedData data = new TradeMapSharedMarkerSavedData();
        ResourceLocation dimension = ResourceLocation.withDefaultNamespace("overworld");
        UUID owner = UUID.randomUUID();
        assertTrue(data.upsertNavigation(new TradeMapSharedMarkerSavedData.NavigationMarker(
            "beacon", dimension, "North", BlockPos.ZERO, owner, false)));
        assertTrue(data.upsertNavigation(new TradeMapSharedMarkerSavedData.NavigationMarker(
            "beacon", dimension, "South", BlockPos.ZERO.above(), owner, true)));
        assertEquals("South", data.navigationMarkers().getFirst().displayName());
        assertTrue(data.navigationMarkers().getFirst().visibleTo(UUID.randomUUID()));
        assertTrue(data.removeNavigation("beacon"));
        assertTrue(data.navigationMarkers().isEmpty());
    }

    @Test
    void broadcastOffHidesNavigationMarkerEvenFromItsOwner() {
        UUID owner = UUID.randomUUID();
        var marker = new TradeMapSharedMarkerSavedData.NavigationMarker("private",
            ResourceLocation.withDefaultNamespace("overworld"), "Private",
            BlockPos.ZERO, owner, false);

        assertFalse(marker.visibleTo(owner));
        assertFalse(marker.visibleTo(UUID.randomUUID()));
    }

    @Test
    void legacyBeaconMarkersFollowTheNewBindingRuleOnReload() {
        var data = new TradeMapSharedMarkerSavedData();
        String id = "player_trade_point|minecraft:overworld|1|80|2";
        var marker = new TradeMapSharedMarkerSavedData.NavigationMarker(id,
            ResourceLocation.parse("minecraft:overworld"), "Waypoint", BlockPos.ZERO, null, true);
        data.upsertNavigation(marker);
        String boundId = "player_trade_point|minecraft:overworld|2|80|2";
        data.upsertPlayerTradePoint(new TradeMapSharedMarkerSavedData.PlayerTradePointMarker(boundId,
            ResourceLocation.withDefaultNamespace("overworld"), "Harbor", BlockPos.ZERO.above(),
            UUID.randomUUID(), false, List.of(), List.of()));
        var loaded = TradeMapSharedMarkerSavedData.load(
            data.save(new net.minecraft.nbt.CompoundTag(), null), null);
        assertTrue(loaded.navigationMarkers().isEmpty());
        assertTrue(loaded.playerTradePoint(boundId).visibleTo(UUID.randomUUID()));
    }

    @Test
    void loginSnapshotsNeverRevealStructuresThePlayerHasNotEntered() throws Exception {
        String sync = Files.readString(CargoVerseTestKit.projectRoot().resolve(
            "src/main/java/cn/or15/cargoverse/trademap/marker/TradeMapSharedMarkerSync.java"));
        String discovery = Files.readString(CargoVerseTestKit.projectRoot().resolve(
            "src/main/java/cn/or15/cargoverse/trademap/marker/TradeMapStructureDiscovery.java"));

        assertFalse(sync.contains("data.structures()"));
        assertFalse(discovery.contains("broadcastFirstDiscovery"));
        assertTrue(discovery.contains("registration.marker(), true"));
    }

    private static TradeMapSharedMarkerSavedData.StructureMarker structure(
        String player, long time) {
        return new TradeMapSharedMarkerSavedData.StructureMarker("instance",
            ResourceLocation.withDefaultNamespace("overworld"),
            ResourceLocation.parse("example:ruin"),
            ResourceLocation.parse("cargoverse:ruins"), "Ruin",
            new BlockPos(10, 70, 20), 0, 0, 20, 30,
            new TradeMapDiscoveryInfo(player, time));
    }
}
