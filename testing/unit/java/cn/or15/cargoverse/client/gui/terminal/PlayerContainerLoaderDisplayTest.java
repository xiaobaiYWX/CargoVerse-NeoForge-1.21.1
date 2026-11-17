package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PlayerContainerLoaderDisplayTest {
    @Test
    void readoutsKeepNamesSeparateFromPhysicalAndMarketValues() {
        var snapshot = new ContainerLoaderDisplaySnapshot(
            7L, "标准集装箱", "cargoverse:test/loaded", 12, 160,
            245.5D, 0.8D,
            "cargoverse:test/good", "测试货物", "fragile", 37.0D,
            100.0D, 1_500.0D, 480, "终币", 12, 18.0D, false);
        assertEquals("12/160pcs", PlayerContainerLoaderDisplay.capacityValue(snapshot));
        assertEquals(9, PlayerContainerLoaderDisplay.LOADED_CARGO_NAME_SLOTS);
        assertEquals("测试货物", PlayerContainerLoaderDisplay.cargoName(snapshot));
        assertEquals("246Kpg", PlayerContainerLoaderDisplay.massValue(245.5D));
        assertEquals("37/100", PlayerContainerLoaderDisplay.stockValue(37.0D,
            100.0D));
        assertEquals("N/A", PlayerContainerLoaderDisplay.stockValue(
            Double.MAX_VALUE, Double.MAX_VALUE));
        assertEquals("1.5KKpg", PlayerContainerLoaderDisplay.unitMassValue(1_500.0D));
        assertEquals("999Kpg", PlayerContainerLoaderDisplay.unitMassValue(999.0D));
        assertEquals("480终币", PlayerContainerLoaderDisplay.priceValue(480, "终币"));
        assertEquals(28, PlayerContainerLoaderDisplay.CONTAINER_NAME_SLOTS);
        assertEquals(17, PlayerContainerLoaderDisplay.CAPACITY_SLOTS);
        assertEquals(18, PlayerContainerLoaderDisplay.MASS_SLOTS);
        assertEquals(160, PlayerContainerLoaderDisplay.TOP_SHORT_VALUE_WIDTH);
        assertEquals(192, PlayerContainerLoaderDisplay.TOP_LONG_VALUE_WIDTH);
        assertEquals(88, PlayerContainerLoaderDisplay.LOADED_CARGO_NAME_WIDTH);
        assertEquals(96, PlayerContainerLoaderDisplay.CAPACITY_X);
        assertEquals(96, PlayerContainerLoaderDisplay.CAPACITY_WIDTH);
        assertEquals(200, PlayerContainerLoaderDisplay.TOP_DELTA_X);
        assertEquals(88, PlayerContainerLoaderDisplay.TOP_DELTA_WIDTH);
    }

    @Test
    void syncedSnapshotRoundTripsAndClampsInvalidValues() {
        var snapshot = new ContainerLoaderDisplaySnapshot(
            9L, "箱", "none", -1, 20, Double.NaN, 2.0D,
            "none", "", "", Double.POSITIVE_INFINITY, Double.NaN, -3.0D,
            -5, null, 1, Double.NaN, false);
        var restored = ContainerLoaderDisplaySnapshot.read(snapshot.write());
        assertEquals(snapshot, restored);
        assertEquals(0, restored.currentUnits());
        assertEquals(0.0D, restored.containerMass());
        assertEquals(0.0D, restored.cargoFillRatio());
        assertEquals(0.0D, restored.tradePointStock());
        assertEquals(0.0D, restored.tradePointMaximumStock());
        assertEquals(0.0D, restored.cargoUnitMass());
        assertEquals(0, restored.cargoTotalPrice());
        assertEquals("", restored.currencyName());
        assertFalse(restored.hasLoadedCargo());
    }

    @Test
    void emptyScanStillCarriesTheRequestedAmountForDeltaMeters() {
        var empty = ContainerLoaderDisplaySnapshot.emptyWithRequestedUnits(63);
        assertFalse(empty.hasContainer());
        assertEquals(63, empty.requestedUnits());
        assertEquals(0.0D, empty.requestedMass());
    }
}
