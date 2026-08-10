package cn.or15.cargoverse.trade;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradePointInventoryServiceTest {
    @Test
    void catchUpIsBoundedByInputsAndOutputCapacity() {
        TradePointDefinition definition = definition(0, 18,
            new TradePointDefinition.Production(true, Map.of("ore", 3), 4));

        TradePointInventoryService.Recovery result = TradePointInventoryService.recover(
            Map.of("ore", 17.0D), Map.of("goods", 2.0D), definition,
            1_000_000L, 1.0D, 0);

        assertEquals(18.0D, result.outputs().get("goods"));
        assertEquals(5.0D, result.inputs().get("ore"));
    }

    @Test
    void elapsedDaysRemainAProductionBudget() {
        TradePointDefinition definition = definition(0, 100,
            new TradePointDefinition.Production(true, Map.of("ore", 3), 4));

        TradePointInventoryService.Recovery result = TradePointInventoryService.recover(
            Map.of("ore", 1_000.0D), Map.of("goods", 0.0D), definition,
            2L, 1.0D, 0);

        assertEquals(8.0D, result.outputs().get("goods"));
        assertEquals(994.0D, result.inputs().get("ore"));
    }

    @Test
    void naturalRecoverySaturatesBeforeRecipeConsumption() {
        TradePointDefinition definition = definition(10, 25,
            new TradePointDefinition.Production(true, Map.of("ore", 3), 4));

        TradePointInventoryService.Recovery result = TradePointInventoryService.recover(
            Map.of("ore", 17.0D), Map.of("goods", 0.0D), definition,
            3L, 1.0D, 0);

        assertEquals(25.0D, result.outputs().get("goods"));
        assertEquals(17.0D, result.inputs().get("ore"));
    }

    private static TradePointDefinition definition(int naturalPerDay, int stockMax,
                                                   TradePointDefinition.Production production) {
        TradePointDefinition.ResourceDefinition output = new TradePointDefinition.ResourceDefinition(
            1.0D, 1.0D, 0.0D, 0, naturalPerDay, stockMax,
            production, TradePointDefinition.Inventory.DISABLED);
        TradePointDefinition.ResourceDefinition input = new TradePointDefinition.ResourceDefinition(
            1.0D, 1.0D, 1.0D, 0, 0, 500,
            TradePointDefinition.Production.DISABLED, new TradePointDefinition.Inventory(true, 0, 10_000));
        return new TradePointDefinition(ResourceLocation.fromNamespaceAndPath("cargoverse", "test"),
            "test", "resource_site", 0, 0.0D, 1.0D, 7, 10, 0.15D,
            new int[]{30}, new int[]{3, 5}, 0.7D, 1.3D, 0.03D, 0.05D,
            1.0D, 1.0D, 24_000L, Map.of("goods", output), Map.of("ore", input),
            List.of(), List.of());
    }
}
