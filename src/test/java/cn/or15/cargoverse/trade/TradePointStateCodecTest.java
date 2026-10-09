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
    @Test void oldVersionsAreRejectedInsteadOfMigrated() {
        CompoundTag root = new CompoundTag(); root.putInt("DataVersion", 8);
        assertTrue(TradePointStateCodec.decode(root).states().isEmpty());
    }

    @Test void versionNineDropsOnlyAcquisitionStockAndPreservesDepletedSalesAndBindings() {
        var catalog = new TradePointResourceCatalog(List.of(
            new TradePointResourceCatalog.SaleEntry("ore", id(ORE), true, 1, 1, 0),
            new TradePointResourceCatalog.SaleEntry("wood", id(WOOD), false, 0, 0, 0)),
            List.of(new TradePointResourceCatalog.AcquisitionEntry("food", id(FOOD))));
        var state = TradePointState.initial("port", 48_000, definition(), catalog)
            .withOutputInventory(Map.of(ORE, 0D));
        state = TradePointTransactionService.applyCargoTrade(state, definition(),
            FOOD, 10, 230, 125, 23, true, 48_001);
        var registration = new TradePointRegistration("test:resource/general/test", "minecraft:overworld",
            new BlockPos(20, 180, 30), Map.of("cargo_manufacturing_platform",
                new TradePointModuleBinding(2, id("test:workshop"), List.of("ore_box"))));
        CompoundTag old = TradePointStateCodec.encode(new CompoundTag(), Map.of("port", state),
            Map.of("port", registration));
        old.putInt("DataVersion", 9);
        CompoundTag point = old.getList("TradePoints", Tag.TAG_COMPOUND).getCompound(0);
        ListTag inputs = new ListTag();
        CompoundTag input = new CompoundTag();
        input.putString("CargoGood", FOOD);
        input.putDouble("Units", 120D);
        inputs.add(input);
        point.put("InputsCargoUnits", inputs);
        CompoundTag acquisition = point.getCompound("ResourceCatalog")
            .getList("Acquisitions", Tag.TAG_COMPOUND).getCompound(0);
        acquisition.putBoolean("CreateInventory", true);
        acquisition.putDouble("InitialAmount", 0);
        acquisition.putDouble("Capacity", 120);
        acquisition.putDouble("DailyConsumption", 0);
        acquisition.putBoolean("AcceptWhenFull", false);

        var data = TradePointEconomySavedData.load(old, null);
        assertTrue(data.isDirty(), "Migrated state must be rewritten even without a transaction");
        CompoundTag saved = data.save(new CompoundTag(), null);
        var decoded = TradePointStateCodec.decode(saved);
        assertEquals(13, saved.getInt("DataVersion"));
        assertEquals(state, decoded.states().get("port"));
        assertEquals(registration, decoded.registrations().get("port"));
        assertEquals(0D, TradePointInventoryService.recover(decoded.states().get("port"), 100).get(ORE));
        assertEquals(Double.MAX_VALUE, TradePointInventoryService.availableSaleUnits(state, WOOD));
        CompoundTag migratedPoint = saved.getList("TradePoints", Tag.TAG_COMPOUND).getCompound(0);
        assertFalse(migratedPoint.contains("InputsCargoUnits"));
        assertEquals(java.util.Set.of("RuleId", "CargoGood",
            "DailyLimitEnabled", "DailyLimitPerGood", "PriceMultiplier"), migratedPoint.getCompound("ResourceCatalog")
            .getList("Acquisitions", Tag.TAG_COMPOUND).getCompound(0).getAllKeys());
    }

    @Test void versionElevenCatalogsDefaultMissingPriceMultipliersToOne() {
        var state = TradePointState.initial("port", 0, definition(), catalog());
        CompoundTag old = TradePointStateCodec.encode(new CompoundTag(),
            Map.of("port", state), Map.of());
        old.putInt("DataVersion", 11);
        CompoundTag resourceCatalog = old.getList("TradePoints", Tag.TAG_COMPOUND)
            .getCompound(0).getCompound("ResourceCatalog");
        resourceCatalog.getList("Sales", Tag.TAG_COMPOUND).forEach(value ->
            ((CompoundTag)value).remove("PriceMultiplier"));
        resourceCatalog.getList("Acquisitions", Tag.TAG_COMPOUND).forEach(value ->
            ((CompoundTag)value).remove("PriceMultiplier"));

        var data = TradePointEconomySavedData.load(old, null);
        assertTrue(data.isDirty());
        var decoded = TradePointStateCodec.decode(data.save(new CompoundTag(), null))
            .states().get("port");
        assertEquals(1.0D, decoded.resourceCatalog().sale(ORE).orElseThrow()
            .priceMultiplier());
        assertEquals(1.0D, decoded.resourceCatalog().acquisition(FOOD).orElseThrow()
            .priceMultiplier());
    }

    @Test void migrationStillRejectsMalformedSaleInventoryInsteadOfSilentlyRefillingIt() {
        var state = TradePointState.initial("port", 0, definition(), catalog());
        CompoundTag old = TradePointStateCodec.encode(new CompoundTag(), Map.of("port", state), Map.of());
        old.putInt("DataVersion", 9);
        old.getList("TradePoints", Tag.TAG_COMPOUND).getCompound(0).remove("OutputCargoUnits");
        assertTrue(TradePointStateCodec.decode(old).states().isEmpty());
    }
}
