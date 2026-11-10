package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.network.OpenNavigationGuideSettingsPacket;
import cn.or15.cargoverse.network.UpdateNavigationGuideSettingsPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NavigationGuideSettingsPacketTest {
    @Test void editorSnapshotAndUpdateRoundTripAllParametersAndDimension() {
        var settings = new NavigationPidSettings(0.07, 0.002, 0.03, 0.5);
        var dimension = ResourceLocation.parse("minecraft:overworld");
        var pos = new BlockPos(123, 83, -456);
        var open = new OpenNavigationGuideSettingsPacket(dimension, pos, settings);
        var update = new UpdateNavigationGuideSettingsPacket(dimension, pos,
            settings.p(), settings.i(), settings.d(), settings.deadZone());
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            OpenNavigationGuideSettingsPacket.STREAM_CODEC.encode(buffer, open);
            assertEquals(open, OpenNavigationGuideSettingsPacket.STREAM_CODEC.decode(buffer));
            UpdateNavigationGuideSettingsPacket.STREAM_CODEC.encode(buffer, update);
            assertEquals(update, UpdateNavigationGuideSettingsPacket.STREAM_CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally { buffer.release(); }
    }

    @Test void packetsSnapshotMutablePositions() {
        var dimension = ResourceLocation.parse("minecraft:overworld");
        var pos = new BlockPos.MutableBlockPos(1, 2, 3);
        var open = new OpenNavigationGuideSettingsPacket(dimension, pos, NavigationPidSettings.DEFAULT);
        var update = new UpdateNavigationGuideSettingsPacket(dimension, pos, 0.05, 0, 0, 1.5);
        pos.set(4, 5, 6);
        assertEquals(new BlockPos(1, 2, 3), open.pos());
        assertEquals(open.pos(), update.pos());
    }
}
