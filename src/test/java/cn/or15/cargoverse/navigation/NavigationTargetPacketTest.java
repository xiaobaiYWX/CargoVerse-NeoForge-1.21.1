package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.network.SetNavigationTargetPacket;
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
            var packet = new SetNavigationTargetPacket(ResourceLocation.parse("minecraft:overworld"), position,
                position == null ? "" : "云港民生集配站");
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                SetNavigationTargetPacket.STREAM_CODEC.encode(buffer, packet);
                assertEquals(packet, SetNavigationTargetPacket.STREAM_CODEC.decode(buffer));
                assertEquals(0, buffer.readableBytes());
            } finally {
                buffer.release();
            }
        }
    }

    @Test void snapshotsDoNotRetainMutablePositions() {
        var mutable = new BlockPos.MutableBlockPos(1, 2, 3);
        var target = new NavigationTarget(ResourceLocation.parse("minecraft:overworld"), mutable);
        var packet = new SetNavigationTargetPacket(target.dimension(), mutable);
        mutable.set(4, 5, 6);
        assertEquals(new BlockPos(1, 2, 3), target.position());
        assertEquals(target.position(), packet.position());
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

    @Test void wireAndStorageBoundNamesToTheSameLength() {
        var dimension = ResourceLocation.parse("minecraft:overworld");
        var target = new NavigationTarget(dimension, BlockPos.ZERO, "导航".repeat(80));
        var packet = new SetNavigationTargetPacket(dimension, BlockPos.ZERO, "导航".repeat(80));
        assertEquals(64, target.name().length());
        assertEquals(target.name(), packet.name());
        assertEquals("", new SetNavigationTargetPacket(dimension, null, "ignored").name());
    }
}
