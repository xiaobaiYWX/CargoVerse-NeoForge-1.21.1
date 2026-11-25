package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.NaturalCargoAcquisitionRow;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NaturalCargoAcquisitionScreenTest {
    @Test void remainingSolidQuotaUsesPiecesAndLiquidRetainsItsExistingDisplay() {
        assertEquals("33 pcs",NaturalCargoAcquisitionScreen.quantity(new NaturalCargoAcquisitionRow("minecraft:apple",33,64,10,10,false,0)));
        assertEquals("0.5",NaturalCargoAcquisitionScreen.quantity(new NaturalCargoAcquisitionRow("cargoverse:liquid/minecraft/water",500,1000,10,10,false,0)));
        var exhausted=new NaturalCargoAcquisitionRow("minecraft:apple",0,64,10,10,false,0);
        assertEquals("0 pcs",NaturalCargoAcquisitionScreen.quantity(exhausted));assertTrue(exhausted.soldOut());
        var unlimited=new NaturalCargoAcquisitionRow("minecraft:bread",0,64,10,10,true,0);
        assertEquals("∞",NaturalCargoAcquisitionScreen.quantity(unlimited));assertFalse(unlimited.soldOut());
    }
    @Test void acquisitionPriceChangesDoNotUseSalePricesAndHandleZeroBases() {
        assertEquals("-20%",NaturalCargoAcquisitionScreen.change(new NaturalCargoAcquisitionRow("minecraft:apple",0,64,10,8,false,0)));
        assertEquals("+8.3%",NaturalCargoAcquisitionScreen.change(new NaturalCargoAcquisitionRow("minecraft:apple",0,64,12,13,false,0)));
        assertEquals("0%",NaturalCargoAcquisitionScreen.change(new NaturalCargoAcquisitionRow("minecraft:apple",0,64,0,0,false,0)));
        assertEquals("---",NaturalCargoAcquisitionScreen.change(new NaturalCargoAcquisitionRow("minecraft:apple",0,64,0,1,false,0)));
        assertEquals("---",NaturalCargoAcquisitionScreen.change(null));
    }
}
