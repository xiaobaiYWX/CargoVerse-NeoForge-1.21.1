package cn.or15.cargoverse.player;

import cn.or15.cargoverse.trade.CargoShippingLicense;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerProfileDefinitionTest {
    @Test
    void loadsBundledDefaultProfileAndDrivesLicenseProgress() throws Exception {
        var resource = getClass().getClassLoader().getResourceAsStream(
            "data/cargoverse/player_profiles/default.json");
        assertTrue(resource != null);
        PlayerProfileDefinition profile;
        try (var reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
            profile = PlayerProfileDefinition.fromJson(PlayerProfileDefinition.DEFAULT_ID,
                JsonParser.parseReader(reader).getAsJsonObject());
        }

        assertEquals(8400, profile.license().levels().get(2).requiredExperience());
        assertEquals(profile.license(), PlayerProfileDefinition.DEFAULT.license());
        assertEquals(18, profile.cargoContainerPoints().budget("X"));
        assertEquals(15000.0D, profile.radarChart().windowCargoUnits());
        assertEquals(500.0D, profile.radarChart().minimumCargoUnits());
        assertEquals(profile.radarChart(), PlayerProfileDefinition.DEFAULT.radarChart());
        assertEquals(0.4D, profile.radarChart().sizeFactor("M"));
        assertEquals(0, profile.cargoContainerPoints().budget("unknown"));
        try (var reader = new InputStreamReader(getClass().getClassLoader().getResourceAsStream(
            "data/cargoverse/cargo_goods/agriculture/bagged_wheat.json"), StandardCharsets.UTF_8)) {
            var wheat = cn.or15.cargoverse.cargo.data.CargoGoodDefinition.fromJson(
                ResourceLocation.parse("cargoverse:agriculture/bagged_wheat"),
                JsonParser.parseReader(reader).getAsJsonObject());
            // Capacity and thresholds both scale by five: preserve full-load trip count.
            assertEquals(600.0D, profile.license().levels().get(1).requiredExperience()
                / wheat.licenseExperiencePerUnit());
        }
        assertEquals("S", CargoShippingLicense.progress(2399).currentLevel());
        assertEquals("M", CargoShippingLicense.progress(2400).currentLevel());
        assertEquals(6000, CargoShippingLicense.progress(2400).remainingScore());
    }

    @Test
    void rejectsIncompleteLicenseAndPointStructures() throws Exception {
        var json = JsonParser.parseString("""
            {
              "schema_version": 1,
              "display_name": "Broken",
              "license": {
                "initial_level": "S",
                "levels": [{"level":"S","required_experience":0}]
              },
              "cargo_container_points": {
                "point_budget_by_license": {"S":1}
              }
            }
            """).getAsJsonObject();

        // Keep the radar fixture current so this test fails for the intended license defect.
        try (var reader = new InputStreamReader(getClass().getClassLoader().getResourceAsStream(
            "data/cargoverse/player_profiles/default.json"), StandardCharsets.UTF_8)) {
            json.add("radar_chart", JsonParser.parseReader(reader).getAsJsonObject().get("radar_chart"));
        }
        var error = assertThrows(IllegalArgumentException.class, () -> PlayerProfileDefinition.fromJson(
            ResourceLocation.fromNamespaceAndPath("test", "broken"), json));
        assertTrue(error.getMessage().contains("license"));
    }
}
