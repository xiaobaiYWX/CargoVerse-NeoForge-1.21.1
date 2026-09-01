package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CargoUnloaderDisplaySnapshotTest {
    @Test
    void snapshotRoundTripsAndClampsUntrustedValues() {
        var snapshot = new CargoUnloaderDisplaySnapshot(12L, "货柜",
            "cargoverse:test/good", "矿石", -1, -2, 2.0D,
            Double.NaN, -4, null, 999, true);
        var restored = CargoUnloaderDisplaySnapshot.read(snapshot.write());
        assertEquals(snapshot, restored);
        assertEquals(0, restored.currentUnits());
        assertEquals(0, restored.maximumUnits());
        assertEquals(1.0D, restored.integrityRatio());
        assertEquals(0.0D, restored.priceModifier());
        assertEquals(0, restored.totalPrice());
        assertEquals("", restored.currencyName());
        assertEquals(100, restored.requestedUnits());
    }

    @Test
    void emptySnapshotKeepsSliderValue() {
        var snapshot = CargoUnloaderDisplaySnapshot.empty(37);
        assertFalse(snapshot.hasContainer());
        assertFalse(snapshot.hasCargo());
        assertEquals(37, snapshot.requestedUnits());
    }

    @Test
    void unsellableCargoStillRetainsContainerPanelData() {
        var snapshot = new CargoUnloaderDisplaySnapshot(8L, "标准货柜",
            "cargoverse:test/good", "测试货物", 14, 60, 0.75D,
            1.2D, 0, "终币", 10, false);
        assertEquals("标准货柜", snapshot.containerName());
        assertEquals("测试货物", snapshot.cargoName());
        assertEquals(14, snapshot.currentUnits());
        assertEquals(60, snapshot.maximumUnits());
        assertFalse(snapshot.sellable());
    }
}
