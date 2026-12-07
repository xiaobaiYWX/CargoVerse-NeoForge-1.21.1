package cn.or15.cargoverse.client.gui.terminal;

import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CargoAcquisitionDisplayTest {
    @Test void actualCargoRemainsPresentWithoutAnAcquisitionQuoteAndUsesItsNativeDenominator() {
        var solid=new CargoUnloaderDisplaySnapshot(1,"Test","minecraft:iron_ingot",Component.translatable("item.minecraft.iron_ingot"),65,640,0,1,0,"VB",256,false)
            .withOperationStep(64);
        assertTrue(solid.hasCargo());assertFalse(solid.sellable());
        assertEquals("65pcs",CargoAcquisitionDisplay.amount(solid));
        var fluid=new CargoUnloaderDisplaySnapshot(1,"Test","cargoverse:liquid/minecraft/water",Component.translatable("block.minecraft.water"),1300,10000,0,1,0,"VB",1,false,CargoKind.LIQUID);
        assertEquals("1300mB",CargoAcquisitionDisplay.amount(fluid));
    }
}
