package cn.or15.cargoverse.cargo.transport;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ItemTransportRulesTest {
    @Test void omittedConditionsPublishNoMetadataWhileInnerZeroBoundsStillPublishDemand() {
        for(boolean omitted:List.of(true,false)) {
            var json=json(); if(omitted) json.remove("transport_conditions");
            var catalog=compile(List.of(property(CAKE.toString(),json)));
            assertEquals(0,catalog.classifications().details().get(CAKE).traits());
            assertEquals("",catalog.resolve(CAKE).affixIdsRaw());
        }
        var json=json();
        json.add("transport_conditions",JsonParser.parseString("""
            {"cargoverse:light_sensitive":{"max_light":0,"loss":{"grace_ticks":0,"interval_ticks":20,"amount":1}}}
            """));
        var catalog=compile(List.of(property(CAKE.toString(),json)));
        assertEquals(cn.or15.cargoverse.cargo.transport.model.TransportPresentation.Trait.LIGHT_SENSITIVE.bit(),
            catalog.classifications().details().get(CAKE).traits());
        assertEquals("cargoverse:transport/property/light_sensitive",catalog.resolve(CAKE).affixIdsRaw());
    }
    private static ResourceLocation id(String s) { return ResourceLocation.parse(s); }
    private static final ResourceLocation CAKE=id("minecraft:cake"),POTATO=id("minecraft:potato"),CUSTOM=id("addon:new_item");
    private static final Set<ResourceLocation> ITEMS=Set.of(CAKE,POTATO,CUSTOM);
    private static JsonObject json() { return JsonParser.parseString("""
        {"schema_version":3,"form":"solid","mass_per_item":0.1,"decal":"cargoverse:decal_food",
         "admission_policy":"standard","transport_conditions":{}}
        """).getAsJsonObject(); }
    private static ItemPropertyDefinition property(String item,JsonObject json) {
        var parts=item.split(":");return ItemPropertyDefinition.fromJson(id(parts[0]+":"+json.get("form").getAsString()+"/"+parts[1]),json);
    }
    private static ItemTransportRules compile(List<ItemPropertyDefinition> properties) {
        return ItemTransportRules.compile(properties,ITEMS,decal->decal.toString().equals("cargoverse:decal_food"));
    }
    @Test void oneFileControlsOnlyItsItemAndFallbackIsCodeOwned() {
        var cake=property(CAKE.toString(),json());var rules=compile(List.of(cake));
        assertEquals(cake.snapshot(),rules.resolve(CAKE));assertEquals(1,rules.classifiedItemCount());
        var fallback=rules.resolve(POTATO);assertTrue(fallback.defaultSource());assertEquals(0.1,fallback.unitMass());
        assertEquals(CargoClass.SOLID,fallback.cargoClass());assertEquals(ItemPropertyDefinition.DEFAULT_DECAL,fallback.decal());
        assertEquals(0,compile(List.of()).classifiedItemCount());
    }
    @Test void namespaceAndNestedPathDetermineIdentityAndDirectoryMustMatchForm() {
        var value=ItemPropertyDefinition.fromJson(id("addon:solid/nested/part"),json());assertEquals(id("addon:nested/part"),value.item());
        assertThrows(IllegalArgumentException.class,()->ItemPropertyDefinition.fromJson(id("minecraft:powder/cake"),json()));
        assertThrows(IllegalArgumentException.class,()->ItemPropertyDefinition.fromJson(id("minecraft:solid/air"),json()));
    }
    @Test void duplicateItemAcrossFormsIsRejectedInEitherOrder() {
        var solid=property(CAKE.toString(),json());var liquid=json();liquid.addProperty("form","liquid");var other=property(CAKE.toString(),liquid);
        var error=assertThrows(IllegalArgumentException.class,()->compile(List.of(solid,other)));
        assertTrue(error.getMessage().contains("minecraft:solid/cake"));assertTrue(error.getMessage().contains("minecraft:liquid/cake"));
        assertThrows(IllegalArgumentException.class,()->compile(List.of(other,solid)));
    }
    @Test void unknownItemsAndDecalsAreRejected() {
        assertThrows(IllegalArgumentException.class,()->compile(List.of(property("missing:item",json()))));
        var invalid=json();invalid.addProperty("decal","minecraft:stone");assertThrows(IllegalArgumentException.class,()->compile(List.of(property(CAKE.toString(),invalid))));
    }
    @Test void requiredFieldsRemovedFormsAndUnexpectedPropertiesFailClosed() {
        for(String field:List.of("schema_version","form","mass_per_item","decal","admission_policy")){
            var invalid=json();invalid.remove(field);assertThrows(RuntimeException.class,()->property(CAKE.toString(),invalid),field);
        }
        for(String field:List.of("price","experience","membership_tag","condition_set","capacity_cost","transport_requirements","transport")){
            var invalid=json();invalid.addProperty(field,1);assertThrows(IllegalArgumentException.class,()->property(CAKE.toString(),invalid),field);
        }
        for(String form:List.of("none","food","bulk","powder","gas","typo")){
            var invalid=json();invalid.addProperty("form",form);assertThrows(IllegalArgumentException.class,()->property(CAKE.toString(),invalid),form);
        }
    }
    @Test void threeFormsDoNotPretendItemPayloadsAreFluidsOrLivingCreatures() {
        var box=new CargoContainerSnapshot("","","","","S",1,100,5,List.of("solid","liquid","living"),List.of(),"",0);
        for(String form:List.of("solid","liquid","living")){
            var value=json();value.addProperty("form",form);var property=property(CAKE.toString(),value);
            assertTrue(property.form().current());assertEquals(form.equals("solid"),box.supports(property.snapshot()));
        }
    }
    @Test void clientMetadataIsClassificationOnly() {
        var catalog=compile(List.of(property(CAKE.toString(),json()),property(POTATO.toString(),json()))).classifications();
        assertEquals(Set.of(CAKE,POTATO),catalog.overrides().keySet());assertEquals(CargoClass.SOLID,catalog.resolve(CUSTOM));
        assertEquals(ItemAdmissionPolicy.STANDARD,catalog.details().get(CAKE).admission());
    }
    @Test void frozenLegacyConditionsKeepIntegerLossAndPerItemParameters() {
        var timed=JsonParser.parseString("""
            {"schema_version":2,"cargo_class":"solid","unit_mass":0.1,"admission_policy":"standard",
             "transport_requirements":[{"id":"cargoverse:time_limit","protection_ticks":100,"loss_interval_ticks":20,"loss_count":10}]}
            """).getAsJsonObject();
        var cake=ItemTransportProfile.fromSnapshot(id("saved:cake"),timed).snapshot();
        assertNull(cake.properties().aging());
        var copy=cake.requirements();copy.get(0).getAsJsonObject().addProperty("loss_count",999);
        assertEquals(10,cake.requirements().get(0).getAsJsonObject().get("loss_count").getAsInt());
        for(String bad:List.of("0","-1","1.5","\"10\"")) {
            var invalid=timed.deepCopy();invalid.getAsJsonArray("transport_requirements").get(0).getAsJsonObject().add("loss_count",JsonParser.parseString(bad));
            assertThrows(IllegalArgumentException.class,()->ItemTransportProfile.fromSnapshot(id("saved:cake"),invalid));
        }
    }
    @Test void liveDefinitionsRejectBothPreviousSchemasEvenWithEmptyConditions() {
        for(int version:List.of(1,2)) {
            var value=json(); value.addProperty("schema_version",version);
            assertThrows(IllegalArgumentException.class,()->property(CAKE.toString(),value));
        }
    }
    @Test void totalMassUsesOneUpwardTenthEvenWithHighPrecisionRules() {
        assertEquals(0.3,property(CAKE.toString(),json()).snapshot().massFor(3));var value=json();value.addProperty("mass_per_item",0.3);
        assertEquals(0.9,property(CAKE.toString(),value).snapshot().massFor(3));value.addProperty("mass_per_item",1_000_000);
        assertEquals(1_000_000D*Integer.MAX_VALUE,property(CAKE.toString(),value).snapshot().massFor(Integer.MAX_VALUE));
        var old=JsonParser.parseString("""
            {"schema_version":2,"cargo_class":"powder","unit_mass":0.055556,"admission_policy":"standard","transport_requirements":[]}
            """).getAsJsonObject();var legacy=ItemTransportProfile.fromSnapshot(id("old:powder"),old).snapshot();
        assertEquals(4.6,legacy.massFor(81));assertEquals(CargoClass.POWDER,legacy.cargoClass());
    }

    @Test void authoredMassAllowsZeroAndRejectsValuesBetweenTenths() {
        var value = json();
        value.addProperty("mass_per_item", 0);
        assertEquals(0, property(CAKE.toString(), value).massPerItem());
        for (double invalid : new double[]{0.05, 0.15}) {
            value.addProperty("mass_per_item", invalid);
            assertThrows(IllegalArgumentException.class, () -> property(CAKE.toString(), value));
        }
    }
}
