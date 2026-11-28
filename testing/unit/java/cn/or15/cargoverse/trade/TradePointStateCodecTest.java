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
        assertThrows(IllegalArgumentException.class, () -> TradePointStateCodec.decode(root));
    }

    @Test void allAbstractEconomyVersionsAreRejectedWithoutMigration() {
        for(int version:new int[]{6,9,10,11,12,13,16,18}) {
            var root=new CompoundTag(); root.putInt("DataVersion",version);
            assertThrows(IllegalArgumentException.class, () -> TradePointStateCodec.decode(root));
        }
    }

    @Test void rejectsMalformedCurrentTradeStateBeforeItCanBeRewritten() {
        var state = TradePointState.initial("port", 0, definition(), catalog());
        var tag = TradePointStateCodec.encode(new CompoundTag(), Map.of("port", state), Map.of());
        tag.getList("TradePoints", Tag.TAG_COMPOUND).getCompound(0).remove("ResourceCatalog");
        assertThrows(IllegalArgumentException.class, () -> TradePointEconomySavedData.load(tag, null));
    }

    @Test void stationRegistrationRoundTripsAndRejectsMissingOffers() {
        var registration = new TradePointRegistration("cargoverse:port", "minecraft:overworld",
            BlockPos.ZERO, Map.of("shop", new TradePointModuleBinding(1, id("cargoverse:shop"), List.of("iron"))));
        var tag = TradePointStateCodec.encode(new CompoundTag(), Map.of(), Map.of("port", registration));
        assertEquals(registration, TradePointStateCodec.decode(tag).registrations().get("port"));
        var row = tag.getList("TradePointDefinitions", Tag.TAG_COMPOUND).getCompound(0);
        row.getList("Modules", Tag.TAG_COMPOUND).getCompound(0).remove("SelectedOffers");
        assertThrows(IllegalArgumentException.class, () -> TradePointStateCodec.decode(tag));
    }

    @Test void previousAbstractInventoryIsRejectedWithoutRefillingIt() {
        var state = TradePointState.initial("port", 0, definition(), catalog());
        CompoundTag old = TradePointStateCodec.encode(new CompoundTag(), Map.of("port", state), Map.of());
        old.putInt("DataVersion", 9);
        old.getList("TradePoints", Tag.TAG_COMPOUND).getCompound(0).remove("OutputCargoUnits");
        assertThrows(IllegalArgumentException.class, () -> TradePointStateCodec.decode(old));
    }
}
