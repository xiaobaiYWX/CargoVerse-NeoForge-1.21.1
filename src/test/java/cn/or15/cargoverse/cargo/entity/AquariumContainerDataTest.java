package cn.or15.cargoverse.cargo.entity;

import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes;
import cn.or15.cargoverse.test.CargoVerseTestKit;
import com.google.gson.*;
import java.nio.file.*;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AquariumContainerDataTest {
    private static final Path DATA=CargoVerseTestKit.projectRoot().resolve("src/main/resources/data");
    private static JsonObject read(Path p) throws Exception {return JsonParser.parseString(Files.readString(p)).getAsJsonObject();}
    @Test void bothSizesHaveWaterHabitatButCannotBeSoldBeforeOwnTemplatesExist() throws Exception {
        for(String size:new String[]{"m","l"}) {
            var id=ResourceLocation.parse("cargoverse:vbs/aquarium_sd_"+size);
            var json=read(DATA.resolve("cargoverse/cargo_containers/vbs/aquarium_sd_"+size+".json"));
            var definition=CargoContainerDefinition.fromJson(id,json);
            assertEquals(size.equals("m")?24:48,definition.capacity());
            assertEquals(size.equals("m")?17:36,definition.emptyMass());
            assertEquals("cargoverse:cargo/vbs/aquarium/vbs_aquarium_sd_"+size,definition.template().toString());
            assertFalse(definition.manufacturable(),"Missing templates must not be sold as buildable containers");
            assertTrue(definition.tags().contains("missing_template"));
            var chamber=LivingChamber.fromJson(json.getAsJsonObject("living_chamber"),id.toString());
            assertEquals("water",chamber.environment());
            var recipe=CargoManufacturingRecipes.parse(id,read(DATA.resolve("cargoverse/cargo_manufacturing_recipes/vbs/aquarium_sd_"+size+".json")));
            assertEquals(id,recipe.container());
            int water=0;
            try(var paths=Files.list(DATA.resolve("minecraft/cargoverse_entity_properties/living"))) {
                for(var p:paths.filter(p->p.toString().endsWith(".json")).toList()) {
                    var property=EntityPropertyDefinition.fromJson(ResourceLocation.parse("minecraft:living/"+p.getFileName().toString().replace(".json","")),read(p));
                    if(!property.environment().equals("water"))continue;
                    water++;
                    assertTrue(definition.capacity()>=property.spaceUnits(),property.entity().toString());
                }
            }
            assertEquals(12,water);
            var abilities=json.getAsJsonObject("abilities");
            assertEquals(15,abilities.getAsJsonObject("cargoverse:light_blocking").get("reduction").getAsInt());
            assertEquals(2,abilities.getAsJsonObject("cargoverse:sealing").get("level").getAsInt());
            assertEquals(5,abilities.getAsJsonObject("cargoverse:cushioning").get("velocity_change_bonus").getAsDouble());
        }
    }
}
