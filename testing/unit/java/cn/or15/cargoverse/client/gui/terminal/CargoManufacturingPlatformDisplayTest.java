package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoManufacturingPlatformDisplayTest {
    @Test
    void solidCapacityUsesPieces() {
        assertEquals("10pcs", CargoManufacturingPlatformDisplay.capacityValue(10, List.of("solid")));
        assertEquals("10U", CargoManufacturingPlatformDisplay.capacityValue(10, List.of("liquid")));
        assertEquals("0U", CargoManufacturingPlatformDisplay.capacityValue(-1, List.of()));
    }

    @Test
    void descriptionWrapsInsideEachManualLine() {
        var content = CargoManufacturingPlatformDisplay.description(
            "A".repeat(40) + "\\nSECOND");

        assertEquals(List.of("A".repeat(32), "A".repeat(8), "SECOND"),
            content.textLines().stream().map(line -> line.text().getString()).toList());
    }
}
