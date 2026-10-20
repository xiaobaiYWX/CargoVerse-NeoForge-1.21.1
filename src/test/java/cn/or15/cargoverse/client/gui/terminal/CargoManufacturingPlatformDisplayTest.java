package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoManufacturingPlatformDisplayTest {
    @Test
    void capacityUsesActualItemUnits() {
        assertEquals("10U", CargoManufacturingPlatformDisplay.capacityValue(10));
        assertEquals("0U", CargoManufacturingPlatformDisplay.capacityValue(-1));
    }

    @Test
    void compatibleCargoIconsFillTheMicroficheWithoutTextOrOverflow() {
        List<SurfaceRect> icons = CargoManufacturingPlatformDisplay
            .compatibleCargoIconBounds(13);

        assertEquals(13, icons.size());
        assertTrue(icons.stream().allMatch(bounds -> bounds.x() >= 0.0D
            && bounds.y() >= 0.0D && bounds.right() <= 108.0D
            && bounds.bottom() <= 84.0D));
    }

    @Test
    void cargoClassDisplayUsesCategoryDecalsAndNoCargoGoodText() {
        var content = CargoManufacturingPlatformDisplay.compatibleCargoClasses(
            List.of("raw_resource", "agriculture"));

        assertTrue(content.textLines().isEmpty());
        assertEquals(List.of(
                ResourceLocation.parse("cargoverse:textures/block/decal/cargo_class/raw_resource.png"),
                ResourceLocation.parse("cargoverse:textures/block/decal/cargo_class/agriculture.png")),
            content.icons().stream().map(icon -> icon.texture()).toList());
    }

    @Test
    void descriptionWrapsInsideEachManualLine() {
        var content = CargoManufacturingPlatformDisplay.description(
            "A".repeat(40) + "\\nSECOND");

        assertEquals(List.of("A".repeat(32), "A".repeat(8), "SECOND"),
            content.textLines().stream().map(line -> line.text().getString()).toList());
    }
}
