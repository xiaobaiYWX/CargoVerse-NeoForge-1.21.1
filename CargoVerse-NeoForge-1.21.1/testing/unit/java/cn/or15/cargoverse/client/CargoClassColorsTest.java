package cn.or15.cargoverse.client;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.trade.CargoClass;
import java.util.HashSet;
import org.junit.jupiter.api.Test;

class CargoClassColorsTest {
    @Test void currentFormsUseDistinctReadableRgbColors() {
        var colors = new HashSet<Integer>();
        for (var type : CargoClass.values()) {
            if (!type.current()) continue;
            int color = CargoClassColors.color(type);
            assertTrue(color >= 0 && color <= 0xFFFFFF);
            assertTrue(colors.add(color), "Duplicate category color: " + type);
            double brightness = 0.2126 * (color >> 16) + 0.7152 * ((color >> 8) & 255) + 0.0722 * (color & 255);
            assertTrue(brightness > 140, "Too dark on a tooltip background: " + type);
        }
        assertEquals(3, colors.size(), "Solid, liquid and living are the three current transport forms");
    }
}
