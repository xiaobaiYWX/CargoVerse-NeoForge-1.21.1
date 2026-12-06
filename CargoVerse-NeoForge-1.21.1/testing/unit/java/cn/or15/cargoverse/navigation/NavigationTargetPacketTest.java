package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.network.PlayerNavigationPacket;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NavigationTargetPacketTest {
    @Test void roundTripsSelectionAndClearWithoutOwnerIdentity() {
        for (BlockPos position : new BlockPos[]{new BlockPos(111, 83, -222), null}) {
            var dimension = ResourceLocation.parse("minecraft:overworld");
            var packet = new PlayerNavigationPacket(dimension, position == null ? null :
                new PlayerNavigationWaypoint(new NavigationTarget(dimension, position, "云港民生集配站"),
                    "harbor", null, 4, null));
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                PlayerNavigationPacket.STREAM_CODEC.encode(buffer, packet);
                assertEquals(packet, PlayerNavigationPacket.STREAM_CODEC.decode(buffer));
                assertEquals(0, buffer.readableBytes());
            } finally {
                buffer.release();
            }
        }
    }

    @Test void snapshotsDoNotRetainMutablePositions() {
        var mutable = new BlockPos.MutableBlockPos(1, 2, 3);
        var target = new NavigationTarget(ResourceLocation.parse("minecraft:overworld"), mutable);
        mutable.set(4, 5, 6);
        assertEquals(new BlockPos(1, 2, 3), target.position());
    }

    @Test void namedDestinationSurvivesStorageWithoutPlayerIdentity() {
        var target = new NavigationTarget(ResourceLocation.parse("minecraft:overworld"),
            new BlockPos(12, 83, -900), "  云港\n贸易点  ");
        assertEquals("云港贸易点", target.name());
        assertEquals(target, NavigationTarget.fromTag(target.toTag()));
        assertNull(NavigationTarget.fromTag(new net.minecraft.nbt.CompoundTag()));
        var malformed = target.toTag();
        malformed.putString("Dimension", "invalid dimension!");
        assertNull(NavigationTarget.fromTag(malformed));
    }

    @Test void nameIsBoundedBeforeStorageAndTransport() {
        var dimension = ResourceLocation.parse("minecraft:overworld");
        var target = new NavigationTarget(dimension, BlockPos.ZERO, "导航".repeat(80));
        assertEquals(64, target.name().length());
    }

    @Test void profilePersistsOnlyTheCurrentWaypointPerPlayerAndSavesClears() {
        var player = java.util.UUID.randomUUID();
        var other = java.util.UUID.randomUUID();
        var dimension = ResourceLocation.parse("minecraft:overworld");
        var target = new NavigationTarget(dimension, new BlockPos(12, 83, -900), "云港贸易点");
        var waypoint = new PlayerNavigationWaypoint(target, "harbor", null, -1, other);
        var profile = new PlayerShippingProfileSavedData();
        profile.setNavigationWaypoint(player, waypoint);
        assertTrue(profile.isDirty());
        var restored = reload(profile);
        assertEquals(waypoint, restored.navigationWaypoint(player));
        assertNull(restored.navigationWaypoint(other));
        restored.setNavigationWaypoint(player, null);
        assertTrue(restored.isDirty());
        assertNull(reload(restored).navigationWaypoint(player));
    }

    private static PlayerShippingProfileSavedData reload(PlayerShippingProfileSavedData profile) {
        return PlayerShippingProfileSavedData.load(
            profile.save(new net.minecraft.nbt.CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY);
    }
}
