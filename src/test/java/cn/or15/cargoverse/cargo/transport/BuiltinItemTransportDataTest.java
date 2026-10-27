package cn.or15.cargoverse.cargo.transport;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.test.CargoVerseTestKit;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonParser;
import java.nio.file.*;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class BuiltinItemTransportDataTest {
    private static final Path DATA=CargoVerseTestKit.projectRoot().resolve("src/main/resources/data");
    private record Catalog(List<ItemPropertyDefinition> properties,ItemTransportRules rules) {}
    private static ResourceLocation id(String s){return ResourceLocation.parse(s);}
    private static Catalog catalog() throws Exception {
        var properties=new ArrayList<ItemPropertyDefinition>();var items=new HashSet<ResourceLocation>();
        try(var namespaces=Files.list(DATA)){for(Path namespace:namespaces.filter(Files::isDirectory).toList()){
            var root=namespace.resolve(ItemPropertyDefinition.DIRECTORY);if(!Files.isDirectory(root))continue;
            try(var files=Files.walk(root)){for(Path file:files.filter(f->f.toString().endsWith(".json")).toList()){
                String relative=root.relativize(file).toString().replace('\\','/').replace(".json","");var json=JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                assertEquals(json.get("schema_version").getAsInt()==3
                    ?Set.of("schema_version","form","unit_mass","decal","admission_policy","transport_conditions")
                    :json.get("schema_version").getAsInt()==2
                    ?Set.of("schema_version","form","unit_mass","decal","admission_policy","transport")
                    :Set.of("schema_version","form","unit_mass","decal","admission_policy","transport_requirements"),json.keySet());
                var property=ItemPropertyDefinition.fromJson(id(namespace.getFileName()+":"+relative),json);assertTrue(items.add(property.item()),property.item().toString());properties.add(property);
                assertTrue(property.decal().getNamespace().equals("cargoverse"));
                assertTrue(Files.exists(DATA.getParent().resolve("assets/cargoverse/blockstates/"+property.decal().getPath()+".json")),property.decal().toString());
            }}
        }}
        return new Catalog(properties,ItemTransportRules.compile(properties,items,x->true));
    }
    @Test void everyItemHasOneDefinitionWithoutGroupTagsOrDatapackDefaults() throws Exception {
        var c=catalog();assertEquals(2315,c.properties.size());assertEquals(2315,c.rules.classifiedItemCount());
        var policies=new HashMap<String,Integer>();for(var p:c.properties){assertEquals(CargoClass.SOLID,p.form());policies.merge(p.admission().id(),1,Integer::sum);assertEquals(p.snapshot(),c.rules.resolve(p.item()));}
        assertEquals(Map.of("standard",2117,"empty_storage",61,"blocked",137),policies);assertEquals(ItemPropertyDefinition.fallback(),c.rules.resolve(id("addon:unconfigured")));
        assertFalse(Files.exists(DATA.resolve("cargoverse/item_transport_profiles/default.json")));assertFalse(Files.exists(DATA.resolve("cargoverse/transport_item_manifest.json")));
    }
    @Test void powdersAndGranulesAreSolidsButUnsafeContentsRemainBlocked() throws Exception {
        var r=catalog().rules;var box=new CargoContainerSnapshot("","","","","S",1,100,5,List.of("solid"),List.of(),"",0);
        for(String item:List.of("minecraft:glass_bottle","minecraft:potion","create:crushed_raw_iron","create:wheat_flour","minecraft:gunpowder","minecraft:bucket")){
            assertEquals(CargoClass.SOLID,r.resolve(id(item)).cargoClass());assertTrue(box.supports(r.resolve(id(item))),item);
        }
        for(String item:List.of("minecraft:water_bucket","minecraft:cod_bucket","minecraft:knowledge_book"))assertFalse(box.supports(r.resolve(id(item))),item);
    }
    @Test void massDistributionAndZeroAdmissionMatchTheCurrentItemSet() throws Exception {
        var counts=new HashMap<Double,Integer>();int admittedZero=0;
        for(var p:catalog().properties){assertTrue(p.unitMass()>=0&&p.unitMass()<=1&&p.unitMass()*10==Math.rint(p.unitMass()*10));counts.merge(p.unitMass(),1,Integer::sum);if(p.unitMass()==0&&p.admission()!=ItemAdmissionPolicy.BLOCKED)admittedZero++;}
        assertEquals(Map.of(0.0,667,0.1,1301,0.2,147,0.3,155,0.4,11,0.5,32,0.8,1,1.0,1),counts);assertEquals(552,admittedZero);
        for(var p:catalog().properties) if(p.item().getPath().startsWith("decal_warning_")) {
            assertEquals(0,p.unitMass()); assertEquals(ItemAdmissionPolicy.STANDARD,p.admission());
            assertEquals(cn.or15.cargoverse.cargo.transport.model.TransportProperties.NONE,p.properties(),
                "A warning picture must not grant a transport condition to its paper item");
        }
    }
    @Test void declarationsChooseDifferentDecalsForTheSameSolidForm() throws Exception {
        var r=catalog().rules;assertEquals(id("cargoverse:decal_food"),r.resolve(id("minecraft:cake")).decal());assertEquals(id("cargoverse:decal_chemical_material"),r.resolve(id("minecraft:gunpowder")).decal());
        assertEquals(r.resolve(id("minecraft:cake")).cargoClass(),r.resolve(id("minecraft:gunpowder")).cargoClass());
        assertNotEquals(r.resolve(id("minecraft:cake")).decal(),r.resolve(id("minecraft:gunpowder")).decal());assertEquals(ItemPropertyDefinition.DEFAULT_DECAL,r.resolve(id("addon:new_item")).decal());
    }
    @Test void reviewedGlassUsesNumericalImpactWhileUnreviewedMetadataDoesNotInventRuntimeRules() throws Exception {
        var c=catalog();assertNull(c.rules.resolve(id("minecraft:beef")).properties().aging());
        var glass=c.rules.resolve(id("minecraft:glass"));
        assertEquals(10,glass.properties().impact().tolerance()); assertEquals(1,glass.properties().impact().damageAmount());
        assertTrue(glass.requirements().isEmpty());
        assertEquals(cn.or15.cargoverse.cargo.transport.model.TransportPresentation.Trait.FRAGILE.bit(),
            c.rules.classifications().details().get(id("minecraft:glass")).traits());
        for(var p:c.properties)for(var risk:p.requirements()){assertTrue(Set.of("fragile","moisture_proof","keep_upright","flammable").contains(risk.id().getPath()));assertEquals(1,risk.parameters().get("loss_count").getAsInt());}
        for(String item:List.of("minecraft:stone","minecraft:glass","minecraft:potion"))assertEquals(500,c.rules.resolve(id(item)).massFor(5000));
        for(String item:List.of("minecraft:paper","minecraft:coal","minecraft:gunpowder"))assertEquals(0,c.rules.resolve(id(item)).massFor(5000));
    }
}
