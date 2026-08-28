package cn.or15.cargoverse.network;

import cn.or15.cargoverse.menu.TradePointTerminalMenu;
import cn.or15.cargoverse.network.dto.TradePointSnapshot;
import cn.or15.cargoverse.network.dto.TradePointSupplyEntry;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

class CargoGoodSnapshotNetworkTest {
    @Test
    void tradePointRoundTripsMoreThan64GoodsAndLongNamespacedIds() {
        var ids = IntStream.range(0, 100).mapToObj(i ->
            "test_addon:construction_material/long_concrete_panel_name_" + i).toList();
        var supplies = ids.stream().map(id -> new TradePointSupplyEntry(id, 10.0D, 500.0D)).toList();
        var expected = new TradePointSnapshot("Port", 1, 0, 20, 1, 0, 100, 24000,
            supplies, supplies, ids, ids);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            TradePointTerminalMenu.writeSnapshotData(buf, expected);
            buf.writeInt(123456);
            assertEquals(expected, TradePointTerminalMenu.readSnapshot(buf));
            assertEquals(123456, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    void malformedCountsAreRejectedInsteadOfTruncated() {
        assertThrows(IllegalArgumentException.class, () -> CargoGoodNetworkLimits.goodsCount(-1));
        assertThrows(IllegalArgumentException.class, () -> CargoGoodNetworkLimits.goodsCount(Integer.MAX_VALUE));
    }
}
