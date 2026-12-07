package cn.or15.cargoverse.worldui;

import cn.or15.cargoverse.cargo.CargoTestFixtures;

import org.junit.jupiter.api.BeforeAll;

import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CargoUnloaderDisplaySnapshotTest {
    @BeforeAll
    static void bootstrap() { CargoTestFixtures.bootstrapNameCodec(); }

    @Test
    void snapshotRoundTripsAndClampsUntrustedValues() {
        var snapshot = new CargoUnloaderDisplaySnapshot(12L, "璐ф煖",
            "minecraft:iron_ingot", Component.translatable("item.minecraft.iron_ingot"), -1, -2, 2.0D,
            Double.NaN, -4, null, 999, true);
        var restored = CargoUnloaderDisplaySnapshot.read(snapshot.write());
        assertEquals(snapshot, restored);
        assertEquals(0, restored.currentUnits());
        assertEquals(0, restored.maximumUnits());
        assertEquals(0.0D, restored.fillRatio());
        assertEquals(0.0D, restored.priceModifier());
        assertEquals(0, restored.totalPrice());
        assertEquals("", restored.currencyName());
        assertEquals(256, restored.requestedUnits());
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
        var snapshot = new CargoUnloaderDisplaySnapshot(8L, "鏍囧噯璐ф煖",
            "cargoverse:test/good", Component.literal("娴嬭瘯璐х墿"), 14, 60, 0.75D,
            1.2D, 0, "缁堝竵", 10, false);
        assertEquals("鏍囧噯璐ф煖", snapshot.containerName());
        assertEquals("娴嬭瘯璐х墿", snapshot.cargoName().getString());
        assertEquals(14, snapshot.currentUnits());
        assertEquals(60, snapshot.maximumUnits());
        assertFalse(snapshot.sellable());
    }
}
