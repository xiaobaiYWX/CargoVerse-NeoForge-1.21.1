package cn.or15.cargoverse.cargo.fluid;

import cn.or15.cargoverse.cargo.content.*;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FluidMediumContractTest {
    @Test void allNativeFluidsUseOneLiquidIdentityAndGasIsNotAnIndependentMedium() {
        var id=ResourceLocation.parse("test:fuel");
        var fluid=new FluidCargoIdentity(id,new CompoundTag());
        assertEquals(CargoKind.LIQUID,fluid.kind());
        assertEquals(ResourceLocation.parse("cargoverse:liquid/test/fuel"),fluid.key());
        assertEquals(id,CargoSelectors.fluidId(fluid.key().toString()));
        assertEquals(3000,CargoKind.LIQUID.nativeCapacity(3));
        assertEquals("300 mB",CargoSelectors.quantity(fluid.key().toString(),300));
        assertThrows(IllegalArgumentException.class,()->CargoKind.require("gas"));
        assertThrows(IllegalArgumentException.class,()->cn.or15.cargoverse.playertrade.PlayerWarehouseType.require("gas"));
    }
    @Test void fluidPropertiesHaveOneDirectoryAndRetainPerFluidMassAndConditions() {
        var json=JsonParser.parseString("{\"schema_version\":3,\"form\":\"liquid\",\"mass_per_bucket\":1,\"decal\":\"cargoverse:decal_none\",\"transport_conditions\":{}}").getAsJsonObject();
        var rules=FluidPropertyDefinition.fromJson(ResourceLocation.parse("test:liquid/fuel"),json).snapshot();
        assertEquals(cn.or15.cargoverse.trade.CargoClass.LIQUID,rules.cargoClass());
        assertEquals(1.3,rules.massFor(1300));assertEquals(.1,rules.massFor(1));
        assertEquals(1,FluidPropertyDefinition.fallback().massPerBucket());
        assertThrows(IllegalArgumentException.class,()->FluidPropertyDefinition.fromJson(ResourceLocation.parse("test:gas/fuel"),json));
        json.addProperty("form","gas");
        assertThrows(IllegalArgumentException.class,()->FluidPropertyDefinition.fromJson(ResourceLocation.parse("test:liquid/fuel"),json));
    }
}
