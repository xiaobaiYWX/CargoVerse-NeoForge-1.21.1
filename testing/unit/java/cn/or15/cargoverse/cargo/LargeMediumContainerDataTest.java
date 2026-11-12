package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.entity.LivingChamber;
import cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes;
import cn.or15.cargoverse.test.CargoVerseTestKit;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LargeMediumContainerDataTest {
    private static final Path DATA = CargoVerseTestKit.projectRoot().resolve("src/main/resources/data/cargoverse");
    private static JsonObject read(String path) throws Exception {
        return JsonParser.parseString(Files.readString(DATA.resolve(path))).getAsJsonObject();
    }

    @Test void largeSizesImproveDispatchEfficiencyWithoutIncreasingNativeDataBudgets() throws Exception {
        for (String series : new String[]{"spl/cistern_sd", "hec/boreas_hd", "vbs/biopod_sd", "vbs/aquarium_sd"}) {
            var previous = read("cargo_containers/" + series + "_l.json");
            var baseAbilities = previous.get("abilities");
            for (String size : new String[]{"x", "xl"}) {
                var id = ResourceLocation.parse("cargoverse:" + series + "_" + size);
                var json = read("cargo_containers/" + id.getPath() + ".json");
                var definition = CargoContainerDefinition.fromJson(id, json);
                var recipe = read("cargo_manufacturing_recipes/" + id.getPath() + ".json");
                assertEquals(id, CargoManufacturingRecipes.parse(id, recipe).container());
                assertEquals(definition.sizeClass().name(), recipe.get("required_license").getAsString());
                assertEquals(baseAbilities, json.get("abilities"));
                assertTrue(definition.capacity() / (double) definition.dispatchPoints()
                    > previous.get("capacity").getAsDouble() / previous.get("dispatch_points").getAsDouble());
                assertTrue(definition.emptyMass() / definition.capacity()
                    < previous.get("empty_mass").getAsDouble() / previous.get("capacity").getAsDouble());
                assertFalse(definition.manufacturable());
                assertTrue(definition.tags().contains("missing_template"));
                if (series.startsWith("vbs/")) {
                    var chamber = LivingChamber.fromJson(json.getAsJsonObject("living_chamber"), id.toString());
                    assertEquals(65536, chamber.maxEntityBytes());
                    assertEquals(1048576, chamber.maxTotalBytes());
                }
                try (var paths = Files.walk(DATA.resolve("trade_points/trade_points_subfunctions/cargo_manufacturing_platform_definitions"))) {
                    for (var path : paths.filter(p -> p.toString().endsWith(".json")).toList()) {
                        assertFalse(Files.readString(path).contains("\"" + id + "\""), "Unavailable template listed: " + path);
                    }
                }
                previous = json;
            }
        }
    }
}
