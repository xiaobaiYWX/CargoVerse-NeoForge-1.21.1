package cn.or15.cargoverse.client.gui.terminal;

import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NaturalCargoAcquisitionDisplayTest {
    @Test void actualCargoRemainsPresentWithoutAnAcquisitionQuoteAndUsesItsNativeDenominator() {
        var solid=new CargoUnloaderDisplaySnapshot(1,"Test","minecraft:iron_ingot","Iron",65,640,0,1,0,"VB",256,false)
            .withOperationStep(64);
        assertTrue(solid.hasCargo());assertFalse(solid.sellable());
        assertEquals("1.015625stk",NaturalCargoAcquisitionDisplay.amount(solid));
        var fluid=new CargoUnloaderDisplaySnapshot(1,"Test","cargoverse:liquid/minecraft/water","Water",1300,10000,0,1,0,"VB",1,false,CargoKind.LIQUID);
        assertEquals("1300mB",NaturalCargoAcquisitionDisplay.amount(fluid));
    }
}
