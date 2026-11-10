package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.network.OpenNavigationGuideMapPacket;
import cn.or15.cargoverse.network.UpdateNavigationGuideDestinationPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NavigationGuideMapPacketTest {
    @Test void namedDestinationAndClearRoundTripWithoutAHandbookOrPlayerId() {
        var dimension = ResourceLocation.parse("minecraft:overworld");
        for (var target : new NavigationTarget[]{null,
            new NavigationTarget(dimension, new BlockPos(1234, 80, -567), "云港集配站")}) {
            var open = new OpenNavigationGuideMapPacket(dimension, BlockPos.ZERO, target);
            var update = new UpdateNavigationGuideDestinationPacket(dimension, BlockPos.ZERO, target);
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                OpenNavigationGuideMapPacket.STREAM_CODEC.encode(buffer, open);
                assertEquals(open, OpenNavigationGuideMapPacket.STREAM_CODEC.decode(buffer));
                UpdateNavigationGuideDestinationPacket.STREAM_CODEC.encode(buffer, update);
                assertEquals(update, UpdateNavigationGuideDestinationPacket.STREAM_CODEC.decode(buffer));
                assertEquals(0, buffer.readableBytes());
            } finally { buffer.release(); }
        }
    }

    @Test void editorPacketsSnapshotTheInstrumentPosition() {
        var dimension = ResourceLocation.parse("minecraft:overworld");
        var pos = new BlockPos.MutableBlockPos(1, 2, 3);
        var open = new OpenNavigationGuideMapPacket(dimension, pos, null);
        var update = new UpdateNavigationGuideDestinationPacket(dimension, pos, null);
        pos.set(4, 5, 6);
        assertEquals(new BlockPos(1, 2, 3), open.pos());
        assertEquals(open.pos(), update.pos());
    }
}
