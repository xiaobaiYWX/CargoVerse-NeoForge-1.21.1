package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class IconMonitorResourcesTest {
    @Test
    void monitorTextureKeepsItsAuthoredDimensions() throws Exception {
        var path = CargoVerseTestKit.projectRoot().resolve(
            "src/main/resources/assets/cargoverse/textures/gui/instruments/icon_monitor/monitor.png");
        var image = ImageIO.read(path.toFile());
        assertNotNull(image);
        assertEquals(IconMonitor.NATIVE_WIDTH, image.getWidth());
        assertEquals(IconMonitor.NATIVE_HEIGHT, image.getHeight());
    }
}
