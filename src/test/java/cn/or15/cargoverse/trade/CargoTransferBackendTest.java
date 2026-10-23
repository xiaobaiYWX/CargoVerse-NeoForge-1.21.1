package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.content.*;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CargoTransferBackendTest {
    @Test void onlyImplementedNativeTransportCanBeDispatched() {
        assertTrue(CargoTransferBackends.supports(CargoKind.SOLID));
        assertEquals(CargoMeasure.ITEMS, CargoTransferBackends.require(CargoKind.SOLID).measure());
        assertTrue(CargoTransferBackends.supports(CargoKind.LIQUID));
        assertEquals(CargoMeasure.LIQUID,CargoTransferBackends.require(CargoKind.LIQUID).measure());
        for (var kind : new CargoKind[]{CargoKind.GAS, CargoKind.LIVING}) {
            assertFalse(CargoTransferBackends.supports(kind));
            assertThrows(IllegalArgumentException.class, () -> CargoTransferBackends.require(kind));
        }
    }
    @Test void selectorsCannotCollideAcrossNativeRegistries() {
        var id = ResourceLocation.parse("test:water");
        assertNotEquals(new CargoKey(CargoKind.SOLID, id), new CargoKey(CargoKind.LIQUID, id));
        var request = new CargoTransferRequest(new CargoKey(CargoKind.LIQUID, id), 3);
        assertEquals(3000, request.nativeAmount(CargoMeasure.LIQUID));
        assertEquals(3, request.operationUnits());
    }
    @Test void invalidRequestsAreRejectedRatherThanSilentlyChangedToOneItem() {
        assertThrows(IllegalArgumentException.class, () -> CargoTransferRequest.items("minecraft:stone", 0));
        assertThrows(IllegalArgumentException.class, () -> CargoTransferRequest.items("none", 1));
        assertThrows(IllegalArgumentException.class, () -> CargoKind.require("powder"));
    }
}
