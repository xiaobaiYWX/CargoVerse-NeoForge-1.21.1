package cn.or15.cargoverse.cargo;
import cn.or15.cargoverse.network.CargoInfoResponsePacket;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CargoInfoServiceTest {
    @Test void emptyContainerHasNoStaleCargoOrTimer() {
        var info=CargoDisplayInfo.fromInstance(CargoContainerSavedDataTest.loaded(1).withLoad(CargoLoad.EMPTY));
        assertFalse(info.hasCargo()); assertEquals(-1,info.remainingTimeTicks(1000)); assertEquals(45,info.mass());
    }
    @Test void massStillUsesKpgAndRejectsNonFiniteValues() {
        assertEquals("69 Kpg",CargoMassFormatter.format(69)); assertEquals("1.60 Kpg",CargoMassFormatter.format(1.6));
        assertEquals("0 Kpg",CargoMassFormatter.format(Double.NaN));
    }
    @Test void massTextNeverLeaksBinaryRoundingTailsOrScientificNotation() {
        assertEquals("0.30 Kpg", CargoMassFormatter.format(0.1D + 0.2D));
        assertEquals("0 Kpg", CargoMassFormatter.format(1.42E-14D));
        assertEquals("0 Kpg", CargoMassFormatter.format(-1.42E-14D));
        assertEquals("1.23 Kpg", CargoMassFormatter.format(1.23456789012345D));
    }
}
