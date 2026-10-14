package cn.or15.cargoverse.network;

import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeMapTradePointMarkersPacketTest {
    @Test
    void roundTripsVisitedTradePointCatalog() {
        TradeMapTradePointMarkersPacket packet =
            new TradeMapTradePointMarkersPacket(List.of(
                new TradeMapTradePointMarkersPacket.Entry("point-1",
                    ResourceLocation.parse("minecraft:overworld"),
                    ResourceLocation.parse("cargoverse:cloud_farm"),
                    "Cloud Farm", 3, new BlockPos(12, 80, -9),
                    0, -20, 30, 10,
                    List.of("cargoverse:wheat", "cargoverse:ore"),
                    List.of("cargoverse:tools"),
                    new TradeMapDiscoveryInfo("Alice", 1234L), "Cloud Industries")));
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());

        TradeMapTradePointMarkersPacket.encode(packet, buffer);

        assertEquals(packet, TradeMapTradePointMarkersPacket.decode(buffer));
    }

    @Test
    void sanitizesCatalogWithoutChangingDefinitionOrder() {
        TradeMapTradePointMarkersPacket.Entry entry =
            new TradeMapTradePointMarkersPacket.Entry("point-1",
                ResourceLocation.parse("minecraft:overworld"),
                ResourceLocation.parse("cargoverse:cloud_farm"), "", 0,
                BlockPos.ZERO, 0, 0, 1, 1,
                List.of("cargoverse:b", "invalid id", "cargoverse:a",
                    "cargoverse:b"),
                List.of(), new TradeMapDiscoveryInfo("", 0L));

        assertEquals(List.of("cargoverse:b", "cargoverse:a"),
            entry.consumedCargoGoods());
    }

    @Test
    void roundTripsEmptyPlayerVisibilitySnapshot() {
        var packet = new TradeMapTradePointMarkersPacket(List.of(), List.of("hidden"), true);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        TradeMapTradePointMarkersPacket.encode(packet, buffer);
        assertEquals(packet, TradeMapTradePointMarkersPacket.decode(buffer));
    }
}
