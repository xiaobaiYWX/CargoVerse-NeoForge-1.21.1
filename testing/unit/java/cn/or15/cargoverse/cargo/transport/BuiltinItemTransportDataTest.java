package cn.or15.cargoverse.cargo.transport;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.CargoDecalPresentation;
import cn.or15.cargoverse.cargo.transport.model.TransportPresentation;
import cn.or15.cargoverse.cargo.transport.model.TransportTypes;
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
                assertEquals(3,json.get("schema_version").getAsInt());
                assertTrue(Set.of("schema_version","form","mass_per_item","decal","admission_policy","transport_conditions").containsAll(json.keySet()));
                assertTrue(json.keySet().containsAll(Set.of("schema_version","form","mass_per_item","decal","admission_policy")));
                var property=ItemPropertyDefinition.fromJson(id(namespace.getFileName()+":"+relative),json);assertTrue(items.add(property.item()),property.item().toString());properties.add(property);
                assertTrue(property.decal().getNamespace().equals("cargoverse"));
                assertTrue(Files.exists(DATA.getParent().resolve("assets/cargoverse/blockstates/"+property.decal().getPath()+".json")),property.decal().toString());
            }}
        }}
        return new Catalog(properties,ItemTransportRules.compile(properties,items,x->true));
    }
    @Test void catalogCompilesEveryExplicitDefinition() throws Exception {
        var c=catalog();assertFalse(c.properties.isEmpty());assertEquals(c.properties.size(),c.rules.classifiedItemCount());
        for(var p:c.properties){assertEquals(CargoClass.SOLID,p.form());assertEquals(p.snapshot(),c.rules.resolve(p.item()));}
        assertEquals(ItemPropertyDefinition.fallback(),c.rules.resolve(id("addon:unconfigured")));
    }
    @Test void transportTestCargoDeclaresEveryCurrentCondition() throws Exception {
        var path=CargoVerseTestKit.projectRoot()
            .resolve("testing/dev/resources/data/cargoverse/cargoverse_item_properties/solid/transport_test_cargo.json");
        var json=JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        var cargo=ItemPropertyDefinition.fromJson(id("cargoverse:solid/transport_test_cargo"),json).snapshot();
        var names=TransportTypes.CONDITIONS.stream().map(TransportTypes.Type::name).sorted().toList();
        var traits=TransportPresentation.traitKeys(TransportPresentation.traits(cargo.properties()));
        assertEquals(names,traits.stream().map(key->key.substring((TransportPresentation.PREFIX+"property.").length())).sorted().toList());
        assertEquals(names,CargoDecalPresentation.of(cargo).conditions());
        assertEquals(ItemAdmissionPolicy.STANDARD,cargo.admissionPolicy());
    }
    @Test void powdersAndGranulesAreSolidsButUnsafeContentsRemainBlocked() throws Exception {
        var r=catalog().rules;var box=new CargoContainerSnapshot("","","","","S",1,100,5,List.of("solid"),List.of(),"",0);
        for(String item:List.of("minecraft:glass_bottle","minecraft:potion","create:crushed_raw_iron","create:wheat_flour","minecraft:gunpowder","minecraft:bucket")){
            assertEquals(CargoClass.SOLID,r.resolve(id(item)).cargoClass());assertTrue(box.supports(r.resolve(id(item))),item);
        }
        for(String item:List.of("minecraft:water_bucket","minecraft:cod_bucket","minecraft:knowledge_book"))assertFalse(box.supports(r.resolve(id(item))),item);
    }
    @Test void reviewedMassTiersPreserveMaterialFamiliesAndAdmission() throws Exception {
        var c=catalog();
        var tiers=Set.of(0.0, 0.01, 0.05, 0.1, 0.2);
        for(var p:c.properties) {
            assertTrue(tiers.contains(p.massPerItem()),p.item().toString());
            assertTrue(p.requirements().isEmpty(),"Legacy affix metadata survived migration");
            if(p.admission()==ItemAdmissionPolicy.BLOCKED) assertEquals(0,p.massPerItem());
            if(p.item().getPath().startsWith("decal_")) {
                assertEquals(0,p.massPerItem());
                assertEquals(cn.or15.cargoverse.cargo.transport.model.TransportProperties.NONE,p.properties(),
                    "A decal must not inherit the condition depicted in its artwork");
            }
        }
        var r=c.rules;
        for(String item:List.of("stone","stone_bricks","end_stone","end_stone_bricks"))
            assertEquals(0.01,r.resolve(id("minecraft:"+item)).unitMass());
        for(String item:List.of("oak_log","oak_planks","oak_stairs"))
            assertEquals(0.01,r.resolve(id("minecraft:"+item)).unitMass());
        assertEquals(0.01,r.resolve(id("minecraft:raw_iron")).unitMass());
        assertEquals(0.01,r.resolve(id("create:crushed_raw_iron")).unitMass());
        assertEquals(0.05,r.resolve(id("create:crushing_wheel")).unitMass());
        assertEquals(0.05,r.resolve(id("minecraft:iron_block")).unitMass());
        assertEquals(0.1,r.resolve(id("minecraft:anvil")).unitMass());
        assertEquals(0.2,r.resolve(id("cargoverse:void_settlement_unit")).unitMass());
        assertFalse(r.resolve(id("cargoverse:enclosure_core")).defaultSource());
    }
    @Test void declarationsChooseDifferentDecalsForTheSameSolidForm() throws Exception {
        var r=catalog().rules;assertEquals(id("cargoverse:decal_food"),r.resolve(id("minecraft:cake")).decal());assertEquals(id("cargoverse:decal_chemical_material"),r.resolve(id("minecraft:gunpowder")).decal());
        assertEquals(r.resolve(id("minecraft:cake")).cargoClass(),r.resolve(id("minecraft:gunpowder")).cargoClass());
        assertNotEquals(r.resolve(id("minecraft:cake")).decal(),r.resolve(id("minecraft:gunpowder")).decal());assertEquals(ItemPropertyDefinition.DEFAULT_DECAL,r.resolve(id("addon:new_item")).decal());
    }
    @Test void solidConditionsUseTheNewEngineAndDoNotChangeTheCargoMedium() throws Exception {
        var r=catalog().rules;
        assertNotNull(r.resolve(id("minecraft:beef")).properties().frozenExposure());
        assertNull(r.resolve(id("minecraft:potato")).properties().frozenExposure());
        var glass=r.resolve(id("minecraft:glass"));
        assertEquals(10,glass.properties().impact().tolerance());
        assertEquals(1,glass.properties().impact().damageAmount());
        assertEquals(cn.or15.cargoverse.cargo.transport.model.TransportPresentation.Trait.FRAGILE.bit(),
            r.classifications().details().get(id("minecraft:glass")).traits());
        assertEquals(32,r.resolve(id("minecraft:stone")).withStackSize(64).massFor(3200));
        assertEquals(8,r.resolve(id("minecraft:egg")).withStackSize(16).massFor(800));
        assertEquals(5,r.resolve(id("minecraft:iron_pickaxe")).withStackSize(1).massFor(50));
        assertEquals(0.7,r.resolve(id("minecraft:stone")).withStackSize(64).massFor(65));
        assertEquals(0,r.resolve(id("minecraft:feather")).withStackSize(64).massFor(3200));
        var frozen=glass.withStackSize(16);
        assertEquals(0.2,frozen.massFor(16));
        assertEquals(frozen.massFor(16),glass.withStackSize(64).massFor(16));
        assertEquals(16,frozen.stackSize());
        assertEquals(64,glass.withStackSize(64).stackSize());
    }
}
