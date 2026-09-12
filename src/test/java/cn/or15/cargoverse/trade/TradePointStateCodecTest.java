package cn.or15.cargoverse.trade;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static cn.or15.cargoverse.trade.TradePointTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class TradePointStateCodecTest {
    @Test void resourceCatalogAndInventoriesRoundTrip() {
        var state = TradePointState.initial("port", 0, definition(), catalog())
            .withInventories(Map.of(FOOD, 8D), Map.of(ORE, 4D));
        CompoundTag encoded = TradePointStateCodec.encode(new CompoundTag(), Map.of("port", state), Map.of());
        assertEquals(state, TradePointStateCodec.decode(encoded).states().get("port"));
    }
    @Test void oldVersionsAreRejectedInsteadOfMigrated() {
        CompoundTag root = new CompoundTag(); root.putInt("DataVersion", 8);
        assertTrue(TradePointStateCodec.decode(root).states().isEmpty());
    }
}
