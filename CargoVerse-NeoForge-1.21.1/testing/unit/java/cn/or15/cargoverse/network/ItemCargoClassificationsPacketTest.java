package cn.or15.cargoverse.network;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.cargo.data.ItemCargoClassifications;
import cn.or15.cargoverse.cargo.transport.ItemTransportMassTier;
import cn.or15.cargoverse.trade.CargoClass;
import io.netty.buffer.Unpooled;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ItemCargoClassificationsPacketTest {
    @Test void currentFormTraitsAndMassTierRoundTrip() {
        var id = ResourceLocation.parse("minecraft:gunpowder");
        var details = Map.of(id,new ItemCargoClassifications.Detail(
            cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy.STANDARD,
            cn.or15.cargoverse.cargo.transport.model.TransportPresentation.ALL_TRAITS, ItemTransportMassTier.VERY_HEAVY));
        var packet = new ItemCargoClassificationsPacket(new ItemCargoClassifications(
            CargoClass.SOLID,Map.of(id,CargoClass.LIVING),details),true,true);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            packet.encode(buf);
            assertEquals(packet,ItemCargoClassificationsPacket.decode(buf));
            assertEquals(0,buf.readableBytes());
            assertThrows(IllegalArgumentException.class, () -> new ItemCargoClassifications.Detail(
                cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy.STANDARD,
                cn.or15.cargoverse.cargo.transport.model.TransportPresentation.ALL_TRAITS+1, ItemTransportMassTier.LIGHT));
        } finally { buf.release(); }
    }
    @Test void roundTripsEveryCategoryInAFullChunkWithoutConsumingTrailingData() {
        var entries = new LinkedHashMap<ResourceLocation, CargoClass>();
        var classes = java.util.Arrays.stream(CargoClass.values()).filter(CargoClass::current).toArray(CargoClass[]::new);
        for (int i = 0; i < ItemCargoClassificationsPacket.CHUNK_SIZE; i++)
            entries.put(ResourceLocation.parse("test:item_" + i), classes[i % classes.length]);
        var packet = new ItemCargoClassificationsPacket(
            new ItemCargoClassifications(CargoClass.SOLID, entries), true, false);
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
            new ItemCargoClassifications(CargoClass.LIQUID, Map.of()), true, true);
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
                buf.writeBoolean(true).writeBoolean(true).writeUtf("solid").writeVarInt(count);
                assertThrows(IllegalArgumentException.class, () -> ItemCargoClassificationsPacket.decode(buf));
            } finally { buf.release(); }
        }
        for (String invalid : new String[]{"none", "", "not_a_form"}) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                buf.writeBoolean(true).writeBoolean(true).writeUtf(invalid).writeVarInt(0);
                assertThrows(IllegalArgumentException.class, () -> ItemCargoClassificationsPacket.decode(buf));
            } finally { buf.release(); }
        }
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeBoolean(true).writeBoolean(true).writeUtf("solid").writeVarInt(1);
            buf.writeUtf("test:item").writeUtf("solid").writeBoolean(true).writeUtf("standard").writeVarInt(0);
            buf.writeByte(255);
            assertThrows(IllegalArgumentException.class, () -> ItemCargoClassificationsPacket.decode(buf));
        } finally { buf.release(); }
    }

    @Test void rejectsDuplicateItemIdsAndOversizedConstruction() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeBoolean(true).writeBoolean(true).writeUtf("solid").writeVarInt(2);
            for (int i = 0; i < 2; i++) buf.writeUtf("test:item").writeUtf("solid").writeBoolean(false);
            assertThrows(IllegalArgumentException.class, () -> ItemCargoClassificationsPacket.decode(buf));
        } finally { buf.release(); }
        var entries = new LinkedHashMap<ResourceLocation, CargoClass>();
        for (int i = 0; i <= ItemCargoClassificationsPacket.CHUNK_SIZE; i++)
            entries.put(ResourceLocation.parse("test:item_" + i), CargoClass.LIQUID);
        assertThrows(IllegalArgumentException.class, () -> new ItemCargoClassificationsPacket(
            new ItemCargoClassifications(CargoClass.LIQUID, entries), true, true));
    }
}
