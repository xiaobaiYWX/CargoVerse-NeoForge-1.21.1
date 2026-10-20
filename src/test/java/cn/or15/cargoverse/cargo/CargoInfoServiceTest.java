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
}
