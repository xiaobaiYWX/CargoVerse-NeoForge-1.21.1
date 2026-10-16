package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class DialMeterTest {
    @Test
    void authoredQuarterMarksRepeatEveryHundredWithoutClamping() {
        assertEquals(-90.0D, DialMeter.pointerDegrees(0));
        assertEquals(0.0D, DialMeter.pointerDegrees(25));
        assertEquals(90.0D, DialMeter.pointerDegrees(50));
        assertEquals(180.0D, DialMeter.pointerDegrees(75));
        assertEquals(-90.0D, DialMeter.pointerDegrees(100));
        assertEquals(0.0D, DialMeter.pointerDegrees(125));
        assertEquals(-180.0D, DialMeter.pointerDegrees(-25));
        assertEquals(-88.2D, DialMeter.pointerDegrees(100.5D), 1.0E-9D);
    }

    @Test
    void threeDigitReadoutShowsTheValueRatherThanItsPositionWithinOneTurn() {
        assertEquals("000", DialMeter.formatValue(0));
        assertEquals("007", DialMeter.formatValue(7));
        assertEquals("126", DialMeter.formatValue(125.6D));
        assertEquals("999", DialMeter.formatValue(999));
        assertEquals("-07", DialMeter.formatValue(-7));
        assertEquals("---", DialMeter.formatValue(1000));
        assertEquals("---", DialMeter.formatValue(-100));
        assertEquals("---", DialMeter.formatValue(Double.NaN));
        assertEquals("---", DialMeter.formatValue(Double.POSITIVE_INFINITY));
    }

    @Test
    void animationRetainsWholeRevolutionsAndContinuesFromAnInterruptedPosition() {
        var state = new DialMeter().createAnimationState();
        long duration = DialMeter.TRANSITION_NANOS;
        assertEquals(0.0D, state.valueAt(0, 0));
        assertEquals(0.0D, state.valueAt(100, 0));
        assertEquals(50.0D, state.valueAt(100, duration / 2));
        assertEquals(50.0D, state.valueAt(200, duration / 2));
        assertEquals(125.0D, state.valueAt(200, duration));
        assertEquals(200.0D, state.valueAt(200, duration * 2));

        assertEquals(0.0D, state.valueAt(Double.NaN, duration * 3));
        assertEquals(99.0D, state.valueAt(99, duration * 3));
        assertEquals(99.0D, state.valueAt(101, duration * 3));
        assertEquals(100.0D, state.valueAt(101, duration * 3 + duration / 2));
        assertEquals(101.0D, state.valueAt(101, duration * 4));
    }

    @Test
    void suppliedBaseAndNeedleKeepTheirNativeDimensions() throws Exception {
        Path textures = CargoVerseTestKit.projectRoot().resolve(
            "src/main/resources/assets/cargoverse/textures/gui/instruments/dial_meter");
        var base = ImageIO.read(textures.resolve("base.png").toFile());
        var pointer = ImageIO.read(textures.resolve("pointer.png").toFile());
        assertNotNull(base);
        assertNotNull(pointer);
        assertEquals(DialMeter.NATIVE_WIDTH, base.getWidth());
        assertEquals(DialMeter.NATIVE_HEIGHT, base.getHeight());
        assertEquals(15, pointer.getWidth());
        assertEquals(45, pointer.getHeight());
    }
}
