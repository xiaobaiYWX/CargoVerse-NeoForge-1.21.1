package cn.or15.cargoverse.network;

import cn.or15.cargoverse.cargo.data.CargoGoodPresentation;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CargoGoodCatalogPacketTest {
    @Test
    void roundTripsMixedIconsAndFullChunksWithoutLeavingUnreadData() {
        Map<String, CargoGoodPresentation> entries = new LinkedHashMap<>();
        for (int i = 0; i < CargoGoodCatalogPacket.CHUNK_SIZE; i++) {
            entries.put("addon:raw_resource/ore_" + i, new CargoGoodPresentation("矿石 " + i,
                i % 2 == 0 ? ResourceLocation.parse("other:textures/gui/ore_" + i + ".png") : null));
        }
        var expected = new CargoGoodCatalogPacket(entries, true, false);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            expected.encode(buf);
            buf.writeInt(54321);
            assertEquals(expected, CargoGoodCatalogPacket.decode(buf));
            assertEquals(54321, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally { buf.release(); }
    }

    @Test
    void roundTripsEmptyReplacementCatalog() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var expected = new CargoGoodCatalogPacket(Map.of(), true, true);
            expected.encode(buf);
            assertEquals(expected, CargoGoodCatalogPacket.decode(buf));
            assertEquals(0, buf.readableBytes());
        } finally { buf.release(); }
    }

    @Test
    void rejectsOversizedAndNegativeCounts() {
        for (int count : new int[]{-1, CargoGoodCatalogPacket.CHUNK_SIZE + 1, Integer.MAX_VALUE}) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                buf.writeBoolean(true).writeBoolean(true).writeVarInt(count);
                assertThrows(IllegalArgumentException.class, () -> CargoGoodCatalogPacket.decode(buf));
            } finally { buf.release(); }
        }
    }

    @Test
    void rejectsInvalidIconAndDuplicateKeysInPacket() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeBoolean(true).writeBoolean(true).writeVarInt(1);
            buf.writeUtf("addon:raw_resource/ore").writeUtf("Ore").writeBoolean(true);
            buf.writeUtf("addon:not_a_texture");
            assertThrows(IllegalArgumentException.class, () -> CargoGoodCatalogPacket.decode(buf));
            buf.clear();
            buf.writeBoolean(true).writeBoolean(true).writeVarInt(2);
            for (int i = 0; i < 2; i++) buf.writeUtf("addon:raw_resource/ore").writeUtf("Ore").writeBoolean(false);
            assertThrows(IllegalArgumentException.class, () -> CargoGoodCatalogPacket.decode(buf));
        } finally { buf.release(); }
    }
}
