package cn.or15.cargoverse.trade;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import cn.or15.cargoverse.trade.production.TradePointProductionLayout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class TradePointStateCodecTest {
    @Test
    void currentStateRoundTripsAcrossAuthoritativeStores() {
        CargoGoodEconomyState economy = new CargoGoodEconomyState(
            "cargoverse:agriculture/agriculture", 1.2D, 0.8D, 1.1D, 0.9D, 2, 3, 4, 5, 600L, 700L);
        TradePointState state = new TradePointState("port", 3, 14.0D, 0.75D,
            900L, 10, 11, 800L, 1, 20.5D, 5L,
            TradePointTestData.layout(), Map.of("cargoverse:agriculture/agriculture", 8.0D), Map.of("cargoverse:raw_resource/ore", 4.0D),
            Map.of("cargoverse:agriculture/agriculture", economy));
        TradePointRegistration registration = new TradePointRegistration(
            "definition", "minecraft:overworld", new BlockPos(1, 2, 3), Map.of(
                "item_shop", new TradePointModuleBinding(1,
                    net.minecraft.resources.ResourceLocation.parse("test:shop/selected"))));
        CompoundTag encoded = TradePointStateCodec.encode(new CompoundTag(),
            Map.of("port", state), Map.of("port", registration));
        TradePointStateCodec.Snapshot decoded = TradePointStateCodec.decode(encoded);

        TradePointState restored = decoded.states().get("port");
        assertEquals(state.tradePointId(), restored.tradePointId());
        assertEquals(state.cargoGoodEconomy(), restored.cargoGoodEconomy());
        assertEquals(state.inputsCargoUnits(), restored.inputsCargoUnits());
        assertEquals(state, restored);
        assertEquals(20.5D, restored.currentDayTradeValue());
        assertEquals(state.productionLayout(), restored.productionLayout());
        assertEquals(registration, decoded.registrations().get("port"));
        assertFalse(encoded.contains("TradePointDynamicStates"));
    }

    @Test
    void unsupportedDataVersionIsDiscarded() {
        CompoundTag root = new CompoundTag();
        root.putInt("DataVersion", 7);
        TradePointStateCodec.Snapshot decoded = TradePointStateCodec.decode(root);
        assertEquals(Map.of(), decoded.states());
        assertEquals(Map.of(), decoded.registrations());
    }

    @Test
    void legacyVersionEightRegistrationWithoutModulesStillLoads() {
        CompoundTag root = new CompoundTag();
        root.putInt("DataVersion", 8);
        root.put("TradePoints", new net.minecraft.nbt.ListTag());
        var rows = new net.minecraft.nbt.ListTag();
        var row = new CompoundTag();
        row.putString("TradePointId", "legacy");
        row.putString("DefinitionId", "test:resource/general/legacy");
        row.putString("DimensionId", "minecraft:overworld");
        row.putLong("Pos", new BlockPos(4, 5, 6).asLong());
        rows.add(row);
        root.put("TradePointDefinitions", rows);

        var registration = TradePointStateCodec.decode(root).registrations().get("legacy");
        assertEquals(Map.of(), registration.modules());
        assertEquals(new BlockPos(4, 5, 6), registration.pos());
    }

    @Test
    void malformedBindingsCannotTurnRecipesIntoFreeProduction() {
        var state = TradePointState.initial("port",0,TradePointTestData.definition(),TradePointTestData.layout());
        for (String field : new String[]{"Inputs","ConsumptionRate"}) {
            var encoded = TradePointStateCodec.encode(new CompoundTag(),Map.of("port",state),Map.of());
            var recipe = encoded.getList("TradePoints",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0)
                .getList("SelectedLines",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0);
            if (field.equals("Inputs")) recipe.remove("Inputs");
            else recipe.getList("Inputs",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).remove(field);
            org.junit.jupiter.api.Assertions.assertTrue(TradePointStateCodec.decode(encoded).states().isEmpty());
        }
    }

    @Test
    void savedRecipesDoNotNeedLivePoolOrSelectorToRestore() {
        var state = TradePointState.initial("port",0,TradePointTestData.definition(),TradePointTestData.layout())
            .withInventories(Map.of(TradePointTestData.FOOD,1.5D),Map.of(TradePointTestData.ORE,2.25D));
        var encoded = TradePointStateCodec.encode(new CompoundTag(),Map.of("port",state),Map.of());
        var restored = TradePointStateCodec.decode(encoded).states().get("port");
        assertEquals(state,restored);
        assertFalse(encoded.toString().contains("selector"));
        assertEquals(Map.of(TradePointTestData.id(TradePointTestData.FOOD),3D),
            restored.productionLayout().selectedLines().getFirst().inputAmounts());
    }

    @Test
    void keepsTwoGoodsOfTheSameClassInSeparateInventoriesAndEconomies() {
        var definition = TradePointDefinition.fallback(
            net.minecraft.resources.ResourceLocation.parse("test:port"));
        var initial = TradePointState.initial("port", 0L, definition);
        var a = new CargoGoodEconomyState("a:raw_resource/ore", 1.2, 0.8, 1, 1, 0, 0, 0, 0, 0, 0);
        var b = new CargoGoodEconomyState("b:raw_resource/ore", 0.7, 1.1, 1, 1, 0, 0, 0, 0, 0, 0);
        var state = initial.withCargoGoodEconomy(Map.of(a.cargoGood(), a, b.cargoGood(), b));
        var encoded = TradePointStateCodec.encode(new CompoundTag(), Map.of("port", state), Map.of());
        var restored = TradePointStateCodec.decode(encoded).states().get("port");
        assertEquals(2, restored.cargoGoodEconomy().size());
        assertEquals(a, restored.cargoGoodEconomy().get(a.cargoGood()));
        assertEquals(b, restored.cargoGoodEconomy().get(b.cargoGood()));
    }

    @Test
    void productionSlotsRoundTripIncludingEmptyAndReorderedSlots() {
        var ore = TradePointTestData.resolved("ore",TradePointTestData.ORE,4,
            TradePointTestData.FOOD,0.75);
        var wood = TradePointTestData.resolved("wood",TradePointTestData.WOOD,4,
            TradePointTestData.FOOD,0.75);
        var slots = new ArrayList<>(Collections.nCopies(5,""));
        slots.set(2,TradePointProductionLayout.lineKey(wood));
        slots.set(4,TradePointProductionLayout.lineKey(ore));
        var layout = new TradePointProductionLayout(List.of(ore,wood),slots);
        var state = TradePointState.initial("port",0,TradePointTestData.definition(),layout);

        var encoded = TradePointStateCodec.encode(new CompoundTag(),Map.of("port",state),Map.of());
        var restored = TradePointStateCodec.decode(encoded).states().get("port");

        assertEquals(slots,restored.productionLayout().lineSlots());
        assertEquals(List.of(wood,ore),restored.productionLayout().activeLines());
    }
}
