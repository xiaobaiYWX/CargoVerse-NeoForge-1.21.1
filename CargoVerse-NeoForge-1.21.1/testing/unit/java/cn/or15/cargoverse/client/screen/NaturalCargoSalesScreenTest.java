package cn.or15.cargoverse.client.screen;
import cn.or15.cargoverse.menu.NaturalCargoSalesRow;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NaturalCargoSalesScreenTest {
    @Test void cardShowsCountsWithoutUnitSuffixes() {
        assertEquals("65",NaturalCargoSalesScreen.quantity(new NaturalCargoSalesRow("minecraft:apple",65,64,0,0,false,0)));
        assertEquals("0.5",NaturalCargoSalesScreen.quantity(new NaturalCargoSalesRow("cargoverse:liquid/minecraft/water",500,1000,0,0,false,0)));
        assertEquals("2",NaturalCargoSalesScreen.quantity(new NaturalCargoSalesRow("cargoverse:living/minecraft/sheep",2,1,0,0,false,0)));
        assertEquals("∞",NaturalCargoSalesScreen.quantity(new NaturalCargoSalesRow("minecraft:apple",0,64,0,0,true,0)));
    }
    @Test void marketDeltaHandlesDiscountsAndZeroBasePrices() {
        assertEquals("-5%",NaturalCargoSalesScreen.change(new NaturalCargoSalesRow("minecraft:apple",0,64,100,95,false,0)));
        assertEquals("+8.3%",NaturalCargoSalesScreen.change(new NaturalCargoSalesRow("minecraft:apple",0,64,12,13,false,0)));
        assertEquals("0%",NaturalCargoSalesScreen.change(new NaturalCargoSalesRow("minecraft:apple",0,64,0,0,false,0)));
        assertEquals("---",NaturalCargoSalesScreen.change(null));
    }
}
