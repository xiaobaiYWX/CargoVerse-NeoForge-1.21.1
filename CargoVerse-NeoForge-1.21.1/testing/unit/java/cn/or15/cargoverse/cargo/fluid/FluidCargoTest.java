package cn.or15.cargoverse.cargo.fluid;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FluidCargoTest {
    @Test void omittedFluidConditionsDoNotInventLiquidDemand() {
        var json=JsonParser.parseString("""
            {"schema_version":3,"form":"liquid","mass_per_bucket":1,"decal":"cargoverse:decal_none","transport_conditions":{}}
            """ ).getAsJsonObject();
        var p=FluidPropertyDefinition.fromJson(ResourceLocation.parse("test:liquid/water"),json);
        assertEquals(cn.or15.cargoverse.cargo.transport.model.TransportProperties.NONE,p.snapshot().properties());
        assertEquals("",p.snapshot().affixIdsRaw());
    }
    private CargoContainerSnapshot equipment() { return new CargoContainerSnapshot("Test","","","","M",1,120,0,List.of("liquid"),List.of(),"",0); }
    private FluidCargoIdentity water() { return new FluidCargoIdentity(ResourceLocation.parse("minecraft:water"),new CompoundTag()); }
    @Test void nativeCapacityAndMassKeepTheFractionalBucket() {
        var load=FluidCargoLoad.load(water(),1300,FluidPropertyDefinition.fallback(),equipment(),0);
        assertEquals(120000,load.capacityIn(equipment())); assertEquals(1.3,load.cargoMass(),1e-12);
        assertEquals(300,load.removeAmount(1000).amount()); assertEquals(.3,load.removeAmount(1000).cargoMass(),1e-12);
        assertNull(load.removeAmount(1300)); assertThrows(IllegalArgumentException.class,()->load.removeAmount(1301));
    }
    @Test void unitsAndSelectorsAreRegistrySpecific() {
        assertEquals("pcs",CargoKind.SOLID.unit()); assertEquals("mB",CargoKind.LIQUID.unit());
        assertEquals("mB",CargoKind.LIQUID.unit()); assertEquals("mob",CargoKind.LIVING.unit());
        assertEquals(CargoKind.LIQUID,CargoSelectors.kind(water().key().toString()));
        assertEquals(ResourceLocation.parse("minecraft:water"),CargoSelectors.fluidId(water().key().toString()));
        assertNotEquals(water().fluidId(),water().key());
    }
    @Test void emptyDisplaysPreserveMediumRatherThanGuessingFromAnAbsentCargo() {
        var loader=cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot.EMPTY.withKind(CargoKind.LIQUID);
        var unloader=cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot.EMPTY.withKind(CargoKind.LIQUID);
        assertFalse(loader.hasCargo()); assertFalse(unloader.hasCargo());
        assertEquals(CargoKind.LIQUID,cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot.read(loader.write()).kind());
        assertEquals(CargoKind.LIQUID,cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot.read(unloader.write()).kind());
        assertEquals(1000,loader.requestedNativeAmount()); assertEquals(1000,unloader.requestedNativeAmount());
    }
    @Test void numericalLossUsesMbAndReplenishmentKeepsTheSession() {
        var property=FluidPropertyDefinition.fromJson(ResourceLocation.parse("test:liquid/water"),JsonParser.parseString("""
            {"schema_version":3,"form":"liquid","mass_per_bucket":2,"decal":"cargoverse:decal_none",
             "transport_conditions":{"cargoverse:volatile":{"loss":{"grace_ticks":0,"interval_ticks":10,"amount":300}}}}
            """).getAsJsonObject());
        var load=FluidCargoLoad.load(water(),2300,property.snapshot(),equipment(),0);
        var reduced=load.removeAmount(300); assertEquals(2000,reduced.amount()); assertEquals(4,reduced.cargoMass());
        assertEquals(reduced.session(),reduced.removeAmount(1000).session());
        var replenished=reduced.append(1000,property.snapshot(),equipment(),30);
        assertEquals(3000,replenished.amount()); assertEquals(load.session(),replenished.session());
    }
    @Test void propertyFilesRejectAmbiguousUnitsAndPathMismatches() {
        var json=JsonParser.parseString("""
            {"schema_version":3,"form":"liquid","mass_per_bucket":1,"decal":"cargoverse:decal_none","transport_conditions":{}}
            """).getAsJsonObject();
        assertThrows(IllegalArgumentException.class,()->FluidPropertyDefinition.fromJson(ResourceLocation.parse("test:solid/water"),json));
        json.addProperty("unit_mass",1);
        assertThrows(IllegalArgumentException.class,()->FluidPropertyDefinition.fromJson(ResourceLocation.parse("test:liquid/water"),json));
    }
    @Test void liveFluidPropertiesRejectPreviousSchemasAndInlineRules() {
        for(int version:List.of(1,2)) {
            var json=JsonParser.parseString("{\"schema_version\":3,\"form\":\"liquid\",\"mass_per_bucket\":1,\"decal\":\"cargoverse:decal_none\"}").getAsJsonObject();
            json.addProperty("schema_version",version);
            assertThrows(IllegalArgumentException.class,()->FluidPropertyDefinition.fromJson(ResourceLocation.parse("test:liquid/water"),json));
        }
        for(String field:List.of("transport", "transport_requirements")) {
            var json=JsonParser.parseString("{\"schema_version\":3,\"form\":\"liquid\",\"mass_per_bucket\":1,\"decal\":\"cargoverse:decal_none\"}").getAsJsonObject();
            json.add(field,new com.google.gson.JsonObject());
            assertThrows(IllegalArgumentException.class,()->FluidPropertyDefinition.fromJson(ResourceLocation.parse("test:liquid/water"),json));
        }
    }
}
