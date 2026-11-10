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
