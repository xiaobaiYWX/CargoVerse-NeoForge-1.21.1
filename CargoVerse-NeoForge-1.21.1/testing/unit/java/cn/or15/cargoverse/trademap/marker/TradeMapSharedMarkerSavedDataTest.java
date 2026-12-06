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
        var reloaded = TradeMapSharedMarkerSavedData.load(
            data.save(new net.minecraft.nbt.CompoundTag(), null), null);
        assertEquals(first, reloaded.structures().iterator().next());
        assertEquals(data.worldId(), reloaded.worldId());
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
    void broadcastTradePointMarkersRoundTripAndCanBeWithdrawn() {
        var data = new TradeMapSharedMarkerSavedData();
        String id = "player_trade_point|minecraft:overworld|2|80|2";
        var marker = new TradeMapSharedMarkerSavedData.PlayerTradePointMarker(id,
            ResourceLocation.withDefaultNamespace("overworld"), "Harbor", BlockPos.ZERO.above(),
            UUID.randomUUID(), List.of(), List.of());
        assertTrue(data.upsertPlayerTradePoint(marker));
        var saved = data.save(new net.minecraft.nbt.CompoundTag(), null);
        assertFalse(saved.contains("NavigationMarkers"));
        var loaded = TradeMapSharedMarkerSavedData.load(saved, null);
        assertEquals(marker, loaded.playerTradePoint(id));
        assertTrue(loaded.removePlayerTradePoint(id));
        assertTrue(loaded.playerTradePoints().isEmpty());
    }

    @Test
    void rejectsPreviousSharedMarkerFormat() {
        var saved = new TradeMapSharedMarkerSavedData().save(new net.minecraft.nbt.CompoundTag(), null);
        saved.putInt("DataVersion", 5);
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
            () -> TradeMapSharedMarkerSavedData.load(saved, null));
    }

    @Test
    void savesWorldIdentityEvenWithoutMarkers() {
        var data = new TradeMapSharedMarkerSavedData();
        assertTrue(data.isDirty());
        assertFalse(data.worldId().equals(new TradeMapSharedMarkerSavedData().worldId()));
        var saved = data.save(new net.minecraft.nbt.CompoundTag(), null);
        var reloaded = TradeMapSharedMarkerSavedData.load(saved, null);
        assertEquals(data.worldId(), reloaded.worldId());
        assertFalse(reloaded.isDirty());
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
            new BlockPos(10, 70, 20), 0, 0, 20, 30,
            new TradeMapDiscoveryInfo(player, time));
    }
}
