package cn.or15.cargoverse.cargo.transport.model;

import com.google.gson.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportModelFixtures.*;

class TransportDefinitionTest {
    @Test void omittedPropertiesDoNotInventRisks() {
        assertEquals(TransportProperties.NONE, properties("{}"));
        assertEquals("{}", TransportJson.writeProperties(TransportProperties.NONE).toString());
    }
    @Test void parsesAllTypedMaterialFactorsAndRoundTrips() {
        var p = properties("""
            {"containment":{"required_level":2,"loss":{"grace_ticks":0,"interval_ticks":1200,"amount":1}},
             "sealing":{"required_level":2,"loss":{"grace_ticks":20,"interval_ticks":100,"amount":10}},
             "impact":{"tolerance":3,"damage_amount":10},
             "water_exposure":{"loss":{"grace_ticks":200,"interval_ticks":400,"amount":1}},
             "light_exposure":{"max":5,"loss":{"grace_ticks":0,"interval_ticks":400,"amount":1}},
             "temperature":{"min":10,"max":60,"loss":{"grace_ticks":200,"interval_ticks":400,"amount":1}},
             "pressure":{"min":0.2,"max":1.5,"loss":{"grace_ticks":0,"interval_ticks":400,"amount":1}},
             "aging":{"budget_ticks":36000,"temperature_rates":{"breakpoints":[20,40],"rates":[0.2,0.5,1]},"loss":{"interval_ticks":400,"amount":1}}}
            """);
        assertEquals(p, TransportJson.properties(TransportJson.writeProperties(p), "roundtrip"));
        assertEquals(.5, p.aging().temperatureRates().at(20));
        assertEquals(1, p.aging().temperatureRates().at(40));
        assertTrue(p.temperature().safe(10)); assertTrue(p.temperature().safe(60));
    }
    @Test void rejectsUnknownOldFieldsAndIncludesResourcePath() {
        for (String source : List.of("{\"affixes\":[]}", "{\"transport_requirements\":[]}", "{\"water_exposure\":true}")) {
            var error = assertThrows(IllegalArgumentException.class, () -> properties(source));
            assertTrue(error.getMessage().contains("test:material.transport"));
        }
        var error = assertThrows(IllegalArgumentException.class, () -> properties("{\"temperature\":{\"typo\":1}}"));
        assertTrue(error.getMessage().contains(".temperature.typo"));
    }
    @Test void numericStringsBooleansNullAndFractionalIntegersAreNotAccepted() {
        for (String amount : List.of("\"1\"", "true", "null", "1.5", "2147483648", "0", "-1"))
            assertThrows(IllegalArgumentException.class, () -> properties("{\"water_exposure\":{\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":" + amount + "}}}"));
        assertThrows(IllegalArgumentException.class, () -> properties("{\"temperature\":null}"));
    }
    @Test void partialLossRangesAndCurvesAreInvalid() {
        for (String source : List.of(
            "{\"water_exposure\":{\"loss\":{\"interval_ticks\":20,\"amount\":1}}}",
            "{\"temperature\":{\"min\":60,\"max\":10,\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":1}}}",
            "{\"pressure\":{\"min\":-1,\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":1}}}",
            "{\"light_exposure\":{\"max\":15,\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":1}}}"))
            assertThrows(IllegalArgumentException.class, () -> properties(source));
        assertThrows(IllegalArgumentException.class, () -> new TransportProperties.Rates(List.of(20.0, 20.0), List.of(1.0, 1.0, 1.0)));
        assertThrows(IllegalArgumentException.class, () -> new TransportProperties.Rates(List.of(20.0), List.of(1.0)));
        assertThrows(IllegalArgumentException.class, () -> new TransportProperties.Rates(List.of(), List.of(0.0)));
        assertThrows(IllegalArgumentException.class, () -> new TransportProperties.Rates(List.of(Double.NaN), List.of(1.0, 1.0)));
    }
    @Test void capabilityOmissionsAreDiagnosedAndLevelsValidated() {
        var partial = TransportJson.capabilities(JsonParser.parseString("{\"sealing_level\":1}").getAsJsonObject(), "test:cabinet");
        assertEquals(6, partial.omittedFields().size()); assertEquals(1, partial.value().sealingLevel());
        partial.value().requireLiquidChamber();
        assertThrows(IllegalArgumentException.class, TransportCapabilities.NONE::requireLiquidChamber);
        assertThrows(IllegalArgumentException.class, () -> new TransportCapabilities(3, 0, 0, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new TransportCapabilities(0, 0, -1, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> TransportJson.capabilities(JsonParser.parseString("{\"special_designs\":[]}").getAsJsonObject(), "test:cabinet"));
    }
    @Test void thermalSettingsCannotExceedFrozenDeviceSupport() {
        var parsed = TransportJson.thermalControl(JsonParser.parseString("""
            {"supported_modes":["cooling"],"target_min":0,"target_max":80,"default_target":15}
            """).getAsJsonObject(), "thermal");
        assertEquals(TransportCapabilities.Mode.OFF, parsed.defaults().mode());
        assertThrows(IllegalArgumentException.class, () -> parsed.validate(new TransportCapabilities.Settings(TransportCapabilities.Mode.HEATING, 20)));
        assertThrows(IllegalArgumentException.class, () -> parsed.validate(new TransportCapabilities.Settings(TransportCapabilities.Mode.COOLING, 81)));
        assertThrows(IllegalArgumentException.class, () -> new TransportCapabilities.ThermalControl(Set.of(TransportCapabilities.Mode.AUTOMATIC), 0, 80, OFF));
        assertThrows(IllegalArgumentException.class, () -> new TransportSnapshot(1, TransportProperties.NONE, TransportCapabilities.NONE, parsed, TransportCalibration.V0));
    }
    @Test void calibrationCannotReverseHigherCapabilityBenefits() {
        var k = TransportCalibration.V0;
        assertThrows(IllegalArgumentException.class, () -> new TransportCalibration(k.version(), List.of(1.0, .2, .4, .1), k.thermalTauTicks(),
            k.thermalSpeedPerSecond(), k.lightReduction(), k.maxPressureDifference(), 100, .8, k.environment(), k.impulse()));
        assertThrows(IllegalArgumentException.class, () -> snapshot(new TransportProperties(null, null, new TransportProperties.Impact(.1, 1), null, null, null, null, null)));
    }
    @Test void nonfiniteValuesAndEmptyRangesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new TransportProperties.Range(Double.POSITIVE_INFINITY, null, loss(20, 1)));
        assertThrows(IllegalArgumentException.class, () -> new TransportProperties.Range(null, null, loss(20, 1)));
        assertThrows(IllegalArgumentException.class, () -> new TransportObservation(0, "world", null, -1.0, null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> new TransportProperties.Loss(-1, 20, 1));
        assertThrows(IllegalArgumentException.class, () -> new TransportProperties.Loss(0, 0, 1));
    }
}
