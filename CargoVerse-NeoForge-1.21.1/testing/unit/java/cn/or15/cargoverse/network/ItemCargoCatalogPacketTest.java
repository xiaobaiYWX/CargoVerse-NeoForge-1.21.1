package cn.or15.cargoverse.network;

import cn.or15.cargoverse.cargo.CargoTestFixtures;

import org.junit.jupiter.api.BeforeAll;

import cn.or15.cargoverse.cargo.content.CargoName;
import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.cargo.data.ItemCargoPresentation;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ItemCargoCatalogPacketTest {
    @BeforeAll
    static void bootstrap() { CargoTestFixtures.bootstrapNameCodec(); }

    @Test
    void roundTripsMixedIconsAndFullChunksWithoutLeavingUnreadData() {
        Map<String, ItemCargoPresentation> entries = new LinkedHashMap<>();
        for (int i = 0; i < ItemCargoCatalogPacket.CHUNK_SIZE; i++) {
            entries.put("addon:raw_resource/ore_" + i, new ItemCargoPresentation(Component.translatable("item.minecraft.potion.effect.healing").append(" " + i),
                i % 2 == 0 ? ResourceLocation.parse("other:textures/gui/ore_" + i + ".png") : null));
        }
        var expected = new ItemCargoCatalogPacket(entries, true, false);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            expected.encode(buf);
            buf.writeInt(54321);
            assertEquals(expected, ItemCargoCatalogPacket.decode(buf));
            assertEquals(54321, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally { buf.release(); }
    }

    @Test
    void roundTripsEmptyReplacementCatalog() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var expected = new ItemCargoCatalogPacket(Map.of(), true, true);
            expected.encode(buf);
            assertEquals(expected, ItemCargoCatalogPacket.decode(buf));
            assertEquals(0, buf.readableBytes());
        } finally { buf.release(); }
    }

    @Test
    void rejectsOversizedAndNegativeCounts() {
        for (int count : new int[]{-1, ItemCargoCatalogPacket.CHUNK_SIZE + 1, Integer.MAX_VALUE}) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                buf.writeBoolean(true).writeBoolean(true).writeVarInt(count);
                assertThrows(IllegalArgumentException.class, () -> ItemCargoCatalogPacket.decode(buf));
            } finally { buf.release(); }
        }
    }

    @Test
    void rejectsInvalidIconAndDuplicateKeysInPacket() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeBoolean(true).writeBoolean(true).writeVarInt(1);
            buf.writeUtf("addon:raw_resource/ore");
            CargoName.write(buf, Component.literal("Ore"));
            buf.writeBoolean(true);
            buf.writeUtf("addon:not_a_texture");
            assertThrows(IllegalArgumentException.class, () -> ItemCargoCatalogPacket.decode(buf));
            buf.clear();
            buf.writeBoolean(true).writeBoolean(true).writeVarInt(2);
            for (int i = 0; i < 2; i++) {
                buf.writeUtf("addon:raw_resource/ore");
                CargoName.write(buf, Component.literal("Ore"));
                buf.writeBoolean(false);
            }
            assertThrows(IllegalArgumentException.class, () -> ItemCargoCatalogPacket.decode(buf));
        } finally { buf.release(); }
    }
}
