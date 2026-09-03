package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.trade.production.TradePointProductionLayout;
import org.junit.jupiter.api.Test;
import java.util.*;
import static cn.or15.cargoverse.trade.TradePointTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class TradePointInventoryServiceTest {
    private TradePointState state(double input,double output) {
        return TradePointState.initial("port",0,definition(),layout()).withInventories(Map.of(FOOD,input),Map.of(ORE,output));
    }
    @Test void catchUpIsBoundedByInputsAndOutputCapacity() {
        var json = config(); json.getAsJsonObject("inventory_profile").getAsJsonObject("output_slots").addProperty("capacity_per_slot",18);
        var result = TradePointInventoryService.recover(state(17,2),definition(json),1_000_000,goods());
        assertEquals(18,result.outputs().get(ORE));
        assertEquals(5,result.inputs().get(FOOD));
    }
    @Test void elapsedScaleRemainsAProductionBudget() {
        var result = TradePointInventoryService.recover(state(1000,0),definition(),2,goods());
        assertEquals(8,result.outputs().get(ORE));
        assertEquals(994,result.inputs().get(FOOD));
    }
    @Test void fractionalOutputUsesIdenticalInputMultiplier() {
        var result = TradePointInventoryService.recover(state(1.5,0),definition(),10,goods());
        assertEquals(2,result.outputs().get(ORE));
        assertEquals(0,result.inputs().get(FOOD));
        result = TradePointInventoryService.recover(state(10,0),definition(),0.125,goods());
        assertEquals(0.5,result.outputs().get(ORE));
        assertEquals(9.625,result.inputs().get(FOOD));
    }
    @Test void noInputMeansNoProductionAndNoNaturalInputRefill() {
        var result = TradePointInventoryService.recover(state(0,0),definition(),5000,goods());
        assertEquals(Map.of(FOOD,0D),result.inputs());
        assertEquals(Map.of(ORE,0D),result.outputs());
    }
    @Test void naturalProductionAndSharedInputsRemainBounded() {
        var lines = new TradePointProductionLayout(List.of(
            resolved("a",ORE,4,FOOD,0.75),resolved("b",WOOD,4,FOOD,0.75)));
        var state = TradePointState.initial("port",0,definition(),lines).withInventories(Map.of(FOOD,4D),Map.of(ORE,0D,WOOD,0D));
        var result = TradePointInventoryService.recover(state,definition(),1,goods());
        assertEquals(0,result.inputs().get(FOOD));
        assertEquals(4,result.outputs().get(ORE));
        assertEquals(4D/3,result.outputs().get(WOOD),1e-9);
        var natural = new TradePointProductionLayout(List.of(resolved("natural",ORE,6,null,0)));
        result = TradePointInventoryService.recover(TradePointState.initial("port",0,definition(),natural),definition(),5000,goods());
        assertEquals(160,result.outputs().get(ORE));
        assertTrue(result.inputs().isEmpty());
    }
    @Test void removedGoodsPauseFrozenBindingsAndLowerCapsNeverDeleteInventory() {
        var s = state(17,200);
        var result = TradePointInventoryService.recover(s,definition(),100,CargoDataSet.EMPTY);
        assertEquals(s.inputsCargoUnits(),result.inputs());
        assertEquals(s.outputCargoUnits(),result.outputs());
        result = TradePointInventoryService.recover(s,definition(),100,goods());
        assertEquals(200,result.outputs().get(ORE));
        assertEquals(17,result.inputs().get(FOOD));
    }

    @Test void onlySlottedLinesRunAndSlotOrderIsProductionPriority() {
        var ore = resolved("ore",ORE,4,FOOD,0.75);
        var wood = resolved("wood",WOOD,4,FOOD,0.75);
        var lines = List.of(ore,wood);
        var slots = new ArrayList<>(Collections.nCopies(5,""));
        slots.set(0,TradePointProductionLayout.lineKey(wood));
        slots.set(1,TradePointProductionLayout.lineKey(ore));
        var layout = new TradePointProductionLayout(lines,slots);
        var state = TradePointState.initial("port",0,definition(),layout)
            .withInventories(Map.of(FOOD,3D),Map.of(ORE,0D,WOOD,0D));

        var result = TradePointInventoryService.recover(state,definition(),1,goods());

        assertEquals(0,result.inputs().get(FOOD));
        assertEquals(4,result.outputs().get(WOOD));
        assertEquals(0,result.outputs().get(ORE));
    }

    @Test void manufacturingInputConsumptionIsAtomicAndSupportsFractionalUnits() {
        TradePointState original = state(10, 0);
        TradePointState consumed = TradePointInventoryService.applyInputConsumption(
            original, Map.of(FOOD, 2.5D));

        assertNotNull(consumed);
        assertEquals(7.5D, consumed.inputsCargoUnits().get(FOOD));
        assertEquals(original.outputCargoUnits(), consumed.outputCargoUnits());
        assertNull(TradePointInventoryService.applyInputConsumption(
            original, Map.of(FOOD, 10.0001D)));
        assertEquals(10.0D, original.inputsCargoUnits().get(FOOD));
    }
}
