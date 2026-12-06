package cn.or15.cargoverse.client.gui.terminal;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoManufacturingPlatformDisplayTest {
    @Test
    void solidCapacityUsesPieces() {
        assertEquals("10pcs", CargoManufacturingPlatformDisplay.capacityValue(10, List.of("solid")));
        assertEquals("10U", CargoManufacturingPlatformDisplay.capacityValue(10, List.of("liquid")));
        assertEquals("0U", CargoManufacturingPlatformDisplay.capacityValue(-1, List.of()));
    }

    @Test
    void descriptionPreservesDatapackTextAndItsAuthoredLineBreaks() {
        String paragraph = "Vulcan来自露天工地的采购清单。".repeat(20);
        assertEquals(paragraph + "\nSECOND",
            CargoManufacturingPlatformDisplay.description(paragraph + "\\nSECOND"));
    }
}
