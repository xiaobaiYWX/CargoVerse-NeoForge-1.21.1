package cn.or15.cargoverse.manufacturing;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CargoManufacturingStockSnapshotTest {
    @Test
    void normalizesRuntimeStockWithoutLosingDeclaredZeroRows() {
        ResourceLocation stone = ResourceLocation.parse("test:stone");
        ResourceLocation ore = ResourceLocation.parse("test:ore");
        Map<ResourceLocation, Double> mutable = new LinkedHashMap<>();
        mutable.put(stone, -4.0D);
        mutable.put(ore, Double.NaN);

        var snapshot = new CargoManufacturingStockSnapshot(mutable);
        mutable.put(stone, 99.0D);

        assertEquals(0.0D, snapshot.amounts().get(stone));
        assertEquals(0.0D, snapshot.amounts().get(ore));
        assertEquals(2, snapshot.amounts().size());
    }

    @Test
    void persistentConsumptionContainsOnlyPositiveConcreteGoods() {
        ResourceLocation stone = ResourceLocation.parse("test:stone");
        ResourceLocation ore = ResourceLocation.parse("test:ore");
        Map<ResourceLocation, Double> plan = new LinkedHashMap<>();
        plan.put(stone, 2.5D);
        plan.put(ore, 0.0D);
        plan.put(null, 10.0D);

        Map<String, Double> persistent =
            CargoManufacturingStockSnapshot.toPersistentUnits(plan);

        assertEquals(Map.of("test:stone", 2.5D), persistent);
        assertFalse(persistent.containsKey("test:ore"));
    }
}
