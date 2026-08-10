package cn.or15.cargoverse.trade;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradePointStateCodecTest {
    @Test
    void currentStateRoundTripsAcrossAllStores() {
        CargoTypeEconomyState economy = new CargoTypeEconomyState(
            "agriculture", 1.2D, 0.8D, 1.1D, 0.9D, 2, 3, 4, 5, 600L, 700L);
        TradePointState state = new TradePointState("port", 3, 14.0D, 0.75D,
            900L, 10, 11, 800L, 1, 20L, 2, 3, 4, 5L,
            new int[]{1, 2, 3}, Map.of("agriculture", 8.0D), Map.of("ore", 4.0D),
            Map.of("agriculture", economy));
        TradePointRegistration registration = new TradePointRegistration(
            "definition", "minecraft:overworld", new BlockPos(1, 2, 3));
        TradePointDynamicState dynamic = new TradePointDynamicState("port", 42, 5, 1.5D,
            List.of(new TradePointSaleSlot("cargo", "agriculture", 2, true)));

        CompoundTag encoded = TradePointStateCodec.encode(new CompoundTag(),
            Map.of("port", state), Map.of("port", registration), Map.of("port", dynamic));
        TradePointStateCodec.Snapshot decoded = TradePointStateCodec.decode(encoded);

        TradePointState restored = decoded.states().get("port");
        assertEquals(state.tradePointId(), restored.tradePointId());
        assertEquals(state.cargoTypeEconomy(), restored.cargoTypeEconomy());
        assertEquals(state.inputsCargoUnits(), restored.inputsCargoUnits());
        assertArrayEquals(state.recentDailyTradeCounts(), restored.recentDailyTradeCounts());
        assertEquals(registration, decoded.registrations().get("port"));
        assertEquals(dynamic, decoded.dynamicStates().get("port"));
    }

    @Test
    void versionFiveLegacyCargoStatsMigrateIntoEconomyState() {
        CompoundTag root = new CompoundTag();
        root.putInt("DataVersion", 5);
        CompoundTag state = new CompoundTag();
        state.putString("TradePointId", "legacy");
        CompoundTag legacy = new CompoundTag();
        legacy.putString("CargoType", "ore");
        legacy.putInt("BoughtCount", 7);
        legacy.putInt("SoldCount", 8);
        legacy.putLong("TradeValue", 900L);
        legacy.putLong("LastTradeGameTime", 1000L);
        ListTag legacyRows = new ListTag();
        legacyRows.add(legacy);
        state.put("CargoTypeStats", legacyRows);
        ListTag states = new ListTag();
        states.add(state);
        root.put("TradePoints", states);

        TradePointState restored = TradePointStateCodec.decode(root).states().get("legacy");
        CargoTypeEconomyState economy = restored.cargoTypeEconomy().get("ore");
        assertEquals(7, economy.boughtCount());
        assertEquals(8, economy.soldCount());
        assertEquals(900L, economy.tradeValue());
        assertTrue(TradePointStateCodec.decode(root).dynamicStates().isEmpty());
    }
}
