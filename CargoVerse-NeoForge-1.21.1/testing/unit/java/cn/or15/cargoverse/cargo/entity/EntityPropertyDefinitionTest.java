package cn.or15.cargoverse.cargo.entity;

import cn.or15.cargoverse.cargo.content.*;
import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EntityPropertyDefinitionTest {
    @Test void oldFrozenChamberHabitatDoesNotGateRestoredPayloads() {
        for (var habitat : java.util.List.of("land", "water")) {
            var tag=new net.minecraft.nbt.CompoundTag();
            tag.putInt("EntityBytes",65536);tag.putInt("TotalBytes",1048576);tag.putString("Environment",habitat);
            var chamber=LivingChamber.read(tag);
            assertEquals(new LivingChamber(65536,1048576),chamber);
            assertFalse(chamber.write().contains("Environment"));
        }
    }
    private JsonObject properties() { return JsonParser.parseString("""
        {"schema_version":3,"form":"living","mass_per_entity":20,"space_units":3,
         "decal":"cargoverse:decal_none","transport_conditions":{}}
        """).getAsJsonObject(); }
    @Test void speciesIdentityDoesNotIncludeIndividualState() {
        var definition=EntityPropertyDefinition.fromJson(ResourceLocation.parse("minecraft:living/sheep"),properties());
        assertEquals(ResourceLocation.parse("minecraft:sheep"),definition.entity());
        assertEquals(3,definition.spaceUnits());
        var selector=CargoSelectors.living(definition.entity());
        assertEquals("cargoverse:living/minecraft/sheep",selector.toString());
        assertEquals(CargoKind.LIVING,CargoSelectors.kind(selector.toString()));
        assertEquals(definition.entity(),CargoSelectors.entityId(selector.toString()));
        assertThrows(IllegalArgumentException.class,()->CargoSelectors.entityId("minecraft:sheep"));
    }
    @Test void malformedUnitsAndUnsupportedIdentityOverridesAreRejected() {
        var file=ResourceLocation.parse("minecraft:living/sheep");
        for(String field:new String[]{"color","owner","age","species","unit_mass"}) {
            var json=properties(); json.addProperty(field,"test");
            assertThrows(IllegalArgumentException.class,()->EntityPropertyDefinition.fromJson(file,json));
        }
        var json=properties(); json.addProperty("space_units",0); var badSpace=json;
        assertThrows(IllegalArgumentException.class,()->EntityPropertyDefinition.fromJson(file,badSpace));
        json=properties(); json.addProperty("mass_per_entity",-1); var badMass=json;
        assertThrows(IllegalArgumentException.class,()->EntityPropertyDefinition.fromJson(file,badMass));
        assertThrows(IllegalArgumentException.class,()->EntityPropertyDefinition.fromJson(ResourceLocation.parse("minecraft:solid/sheep"),properties()));
    }
    @Test void existingTransportConditionsCompileForLivingCargo() {
        var json=properties(); json.add("transport_conditions",JsonParser.parseString("""
            {"cargoverse:fragile":{"max_velocity_change":10,"damage_amount":1}}
            """));
        var definition=EntityPropertyDefinition.fromJson(ResourceLocation.parse("test:living/custom_sheep"),json);
        assertNotNull(definition.transport());
        json.add("transport_conditions",new JsonArray());
        assertThrows(IllegalArgumentException.class,()->EntityPropertyDefinition.fromJson(ResourceLocation.parse("test:living/custom_sheep"),json));
    }
    @Test void chamberLimitsDoNotDependOnSpeciesHabitat() {
        var json=properties();var file=ResourceLocation.parse("test:living/example");
        assertNotNull(EntityPropertyDefinition.fromJson(file,json));
        json.addProperty("environment","water");assertThrows(IllegalArgumentException.class,()->EntityPropertyDefinition.fromJson(file,json));
        json.addProperty("environment","anything");assertThrows(IllegalArgumentException.class,()->EntityPropertyDefinition.fromJson(file,json));
        var chamber=JsonParser.parseString("{}").getAsJsonObject();
        assertEquals(65536,LivingChamber.fromJson(chamber,"test").maxEntityBytes());
        var obsolete=chamber.deepCopy();obsolete.addProperty("max_width",2);
        assertThrows(IllegalArgumentException.class,()->LivingChamber.fromJson(obsolete,"test"));
        var oldCount=chamber.deepCopy();oldCount.addProperty("max_entities",32);
        var obsoleteCount=oldCount;assertThrows(IllegalArgumentException.class,()->LivingChamber.fromJson(obsoleteCount,"test"));
        chamber.addProperty("max_total_bytes",1024);assertThrows(IllegalArgumentException.class,()->LivingChamber.fromJson(chamber,"test"));
    }

}
