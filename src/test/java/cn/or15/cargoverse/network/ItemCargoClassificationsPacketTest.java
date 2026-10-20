package cn.or15.cargoverse.network;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.cargo.data.ItemCargoClassifications;
import cn.or15.cargoverse.trade.CargoClass;
import io.netty.buffer.Unpooled;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ItemCargoClassificationsPacketTest {
    @Test void roundTripsEveryCategoryInAFullChunkWithoutConsumingTrailingData() {
        var entries = new LinkedHashMap<ResourceLocation, CargoClass>();
        var classes = CargoClass.values();
        for (int i = 0; i < ItemCargoClassificationsPacket.CHUNK_SIZE; i++)
            entries.put(ResourceLocation.parse("test:item_" + i), classes[1 + i % (classes.length - 1)]);
        var packet = new ItemCargoClassificationsPacket(
            new ItemCargoClassifications(CargoClass.GENERAL_SUPPLIES, entries), true, false);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            packet.encode(buf);
            buf.writeInt(12345);
            assertEquals(packet, ItemCargoClassificationsPacket.decode(buf));
            assertEquals(12345, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally { buf.release(); }
    }

    @Test void emptySnapshotStillSynchronizesAChangedDefault() {
        var packet = new ItemCargoClassificationsPacket(
            new ItemCargoClassifications(CargoClass.FOOD, Map.of()), true, true);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            packet.encode(buf);
            assertEquals(packet, ItemCargoClassificationsPacket.decode(buf));
            assertEquals(0, buf.readableBytes());
        } finally { buf.release(); }
    }

    @Test void rejectsInvalidCountsAndCategoryOrdinals() {
        for (int count : new int[]{-1, 257, Integer.MAX_VALUE}) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                buf.writeBoolean(true).writeBoolean(true).writeVarInt(CargoClass.FOOD.ordinal()).writeVarInt(count);
                assertThrows(IllegalArgumentException.class, () -> ItemCargoClassificationsPacket.decode(buf));
            } finally { buf.release(); }
        }
        for (int ordinal : new int[]{-1, 0, CargoClass.values().length, Integer.MAX_VALUE}) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                buf.writeBoolean(true).writeBoolean(true).writeVarInt(ordinal).writeVarInt(0);
                assertThrows(IllegalArgumentException.class, () -> ItemCargoClassificationsPacket.decode(buf));
            } finally { buf.release(); }
        }
    }

    @Test void rejectsDuplicateItemIdsAndOversizedConstruction() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeBoolean(true).writeBoolean(true).writeVarInt(CargoClass.FOOD.ordinal()).writeVarInt(2);
            for (int i = 0; i < 2; i++) buf.writeUtf("test:item").writeVarInt(CargoClass.FOOD.ordinal());
            assertThrows(IllegalArgumentException.class, () -> ItemCargoClassificationsPacket.decode(buf));
        } finally { buf.release(); }
        var entries = new LinkedHashMap<ResourceLocation, CargoClass>();
        for (int i = 0; i <= ItemCargoClassificationsPacket.CHUNK_SIZE; i++)
            entries.put(ResourceLocation.parse("test:item_" + i), CargoClass.FOOD);
        assertThrows(IllegalArgumentException.class, () -> new ItemCargoClassificationsPacket(
            new ItemCargoClassifications(CargoClass.FOOD, entries), true, true));
    }
}
