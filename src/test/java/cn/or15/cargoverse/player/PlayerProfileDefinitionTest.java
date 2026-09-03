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

        assertEquals(420, profile.license().levels().get(2).requiredExperience());
        assertEquals(18, profile.cargoContainerPoints().budget("X"));
        assertEquals(0.1D, profile.radarChart().integrityScoreStep());
        assertEquals(0, profile.cargoContainerPoints().budget("unknown"));
        assertEquals("M", CargoShippingLicense.progress(120).currentLevel());
        assertEquals(300, CargoShippingLicense.progress(120).remainingScore());
    }

    @Test
    void rejectsIncompleteLicenseAndPointStructures() {
        var json = JsonParser.parseString("""
            {
              "schema_version": 1,
              "display_name": "Broken",
              "radar_chart": {
                "shipping_count_k": 1,
                "earned_amount_k": 1,
                "carrier_time_k_seconds": 1,
                "total_weight_k": 1,
                "integrity_score_step": 0.1
              },
              "license": {
                "initial_level": "S",
                "levels": [{"level":"S","required_experience":0}]
              },
              "cargo_container_points": {
                "point_budget_by_license": {"S":1}
              }
            }
            """).getAsJsonObject();

        assertThrows(IllegalArgumentException.class, () -> PlayerProfileDefinition.fromJson(
            ResourceLocation.fromNamespaceAndPath("test", "broken"), json));
    }
}
