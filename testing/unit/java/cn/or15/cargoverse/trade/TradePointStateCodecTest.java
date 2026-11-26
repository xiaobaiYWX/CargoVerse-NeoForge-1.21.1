package cn.or15.cargoverse.trade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.BlockPos;
import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.List;

import static cn.or15.cargoverse.trade.TradePointTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class TradePointStateCodecTest {
    @Test void resourceCatalogAndInventoriesRoundTrip() {
        var state = TradePointState.initial("port", 0, definition(), catalog())
            .withOutputInventory(Map.of(ORE, 4D));
        CompoundTag encoded = TradePointStateCodec.encode(new CompoundTag(), Map.of("port", state), Map.of());
        assertEquals(state, TradePointStateCodec.decode(encoded).states().get("port"));
    }
    @Test void dailyAcquisitionQuotaRoundTrips() {
        var limitedCatalog = new TradePointResourceCatalog(List.of(), List.of(
            new TradePointResourceCatalog.AcquisitionEntry("food", id(FOOD),
                true, 40, 1.25D)));
        var state = TradePointState.initial("port", 0, definition(),
            limitedCatalog).withCurrentDayAcquisitionUnits(Map.of(FOOD, 17));
        CompoundTag encoded = TradePointStateCodec.encode(new CompoundTag(),
            Map.of("port", state), Map.of());
        assertEquals(state,
            TradePointStateCodec.decode(encoded).states().get("port"));
    }
    @Test void dailyShopSalesRoundTrip() {
        var state = TradePointState.initial("port", 0, definition(), catalog())
            .withCurrentDayShopSales(Map.of("iron_pack", 7));
        CompoundTag encoded = TradePointStateCodec.encode(new CompoundTag(),
            Map.of("port", state), Map.of());
        assertEquals(state,
            TradePointStateCodec.decode(encoded).states().get("port"));
    }
    @Test void stationQuotePricesAndBothExperienceRatesRoundTrip() {
        var quotes=new TradePointResourceCatalog(List.of(
            new TradePointResourceCatalog.SaleEntry("iron", id(ORE),true,10,100,1,1,7)),List.of(
            new TradePointResourceCatalog.AcquisitionEntry("food",id(FOOD),true,40,1,9,2,3)));
        var state=TradePointState.initial("port",0,definition(),quotes);
        var encoded=TradePointStateCodec.encode(new CompoundTag(),Map.of("port",state),Map.of());
        assertEquals(state,TradePointStateCodec.decode(encoded).states().get("port"));
    }
    @Test void preservesTradeDayAndBusinessStateWhenDiscardingLegacyActivity() {
        var limitedCatalog = new TradePointResourceCatalog(catalog().sales(), List.of(
            new TradePointResourceCatalog.AcquisitionEntry("food", id(FOOD),
                true, 40, 1.25D)));
        var config = definition();
        var state = TradePointState.initial("port", 5 * config.ticksPerDay(), config, limitedCatalog)
            .withOutputInventory(Map.of(ORE, 4D))
            .withCurrentDayAcquisitionUnits(Map.of(FOOD, 17))
            .withCurrentDayShopSales(Map.of("iron_pack", 7))
            .withSupply(1, TradePointSupplyProgress.EMPTY);
        var registration = new TradePointRegistration("test:resource/general/port",
            "minecraft:overworld", new BlockPos(1, 2, 3), Map.of());
        CompoundTag legacy = TradePointStateCodec.encode(new CompoundTag(),
            Map.of("port", state), Map.of("port", registration));
        legacy.putInt("DataVersion", 16);
        var row = legacy.getList("TradePoints", Tag.TAG_COMPOUND).getCompound(0);
        row.remove("LastSettledDay");
        row.remove("DailyTradeValue");
        row.putLong("LastActivityDay", 5L);
        row.putDouble("Activity", 0.75D);
        row.putDouble("CurrentDayTradeValue", 540.5D);
        row.putInt("InactiveDays", 3);

        var loaded = TradePointEconomySavedData.load(legacy, null);
        assertEquals(state, loaded.currentState("port"));
        assertEquals(registration, loaded.registrationFor("port"));
        assertTrue(loaded.isDirty());
        assertSame(loaded.currentState("port"),
            TradePointDayProcessor.recover(loaded.currentState("port"), 5 * config.ticksPerDay(), config));

        var rewritten = loaded.save(new CompoundTag(), null);
        var updated = rewritten.getList("TradePoints", Tag.TAG_COMPOUND).getCompound(0);
        assertEquals(17, rewritten.getInt("DataVersion"));
        assertEquals(5L, updated.getLong("LastSettledDay"));
        assertEquals(0L, updated.getLong("DailyTradeValue"));
        for (String key : List.of("Activity", "InactiveDays", "LastActivityDay", "CurrentDayTradeValue")) {
            assertFalse(updated.contains(key), key);
        }
    }

    @Test void oldVersionsAreRejectedInsteadOfMigrated() {
        CompoundTag root = new CompoundTag(); root.putInt("DataVersion", 8);
        assertTrue(TradePointStateCodec.decode(root).states().isEmpty());
    }

    @Test void allAbstractEconomyVersionsAreRejectedWithoutMigration() {
        for(int version:new int[]{9,10,11,12,13}) {
            var root=new CompoundTag(); root.putInt("DataVersion",version);
            assertTrue(TradePointStateCodec.decode(root).states().isEmpty());
            assertTrue(TradePointStateCodec.decode(root).registrations().isEmpty());
        }
    }

    @Test void previousAbstractInventoryIsRejectedWithoutRefillingIt() {
        var state = TradePointState.initial("port", 0, definition(), catalog());
        CompoundTag old = TradePointStateCodec.encode(new CompoundTag(), Map.of("port", state), Map.of());
        old.putInt("DataVersion", 9);
        old.getList("TradePoints", Tag.TAG_COMPOUND).getCompound(0).remove("OutputCargoUnits");
        assertTrue(TradePointStateCodec.decode(old).states().isEmpty());
    }
}
