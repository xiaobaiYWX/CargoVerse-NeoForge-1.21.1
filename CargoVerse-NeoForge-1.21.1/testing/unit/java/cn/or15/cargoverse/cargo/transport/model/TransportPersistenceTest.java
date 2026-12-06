package cn.or15.cargoverse.cargo.transport.model;

import com.google.gson.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportModelFixtures.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor.*;

class TransportPersistenceTest {
    @Test void supersededPressureEnvelopesAreQuarantinedAndCurrentStateHasNoReleaseFields() {
        var rules=snapshot(TransportProperties.NONE);
        var raw=TransportJson.writeSnapshot(rules); raw.addProperty("format_version",5);
        var old=TransportJson.restoreSnapshot(raw,"retired-rules");
        assertTrue(old.quarantined()); assertEquals(raw,old.raw());
        var state=TransportJson.writeState(TransportState.EMPTY);
        assertFalse(state.has("pressure_releasing"));
        state.addProperty("format_version",2);
        var oldState=TransportJson.restoreState(state,rules,"retired-state");
        assertTrue(oldState.quarantined()); assertEquals(state,oldState.raw());
    }
    @Test void changingOnlyManufacturingDefaultsDoesNotInvalidateRunningCompatibility() {
        var rules = snapshot(TransportProperties.NONE, new TransportCapabilities(0, 0, 0, 0, 1, 0));
        var support = rules.thermalControl();
        var other = new TransportSnapshot(1, rules.properties(), rules.capabilities(),
            new TransportCapabilities.ThermalControl(support.supportedModes(), support.targetMin(), support.targetMax(),
                new TransportCapabilities.Settings(TransportCapabilities.Mode.COOLING, 20)), rules.calibration());
        assertNotEquals(rules, other); assertTrue(rules.compatibleWith(other));
    }
    @Test void atomicSessionRestoresBothEventSequenceAndEnvironmentAsPaused() {
        var p = new TransportProperties(null, null, new TransportProperties.Impact(3, 10), null, null, null, null,
            new TransportProperties.Aging(100, new TransportProperties.Rates(List.of(), List.of(.5)), loss(20, 1)));
        var rules = snapshot(p);
        var state = new TransportState(TransportInteriorState.UNKNOWN, 50.5, Map.of(AGING, new TransportState.ViolationTimer(49.5, 0)), 42, true, at(100));
        var sampler = new TransportImpactSampler.State(42, 5, true, true);
        var session = new TransportSession(rules, OFF, state, sampler);
        var raw = TransportJson.writeSession(session);
        var restored = TransportJson.restoreSession(raw, "container.transport");
        assertFalse(restored.quarantined()); assertEquals(session.paused(), restored.value());
        assertTrue(restored.value().compatibleWith(rules));
        var changed = TransportJson.writeSnapshot(rules); changed.getAsJsonObject("transport").getAsJsonObject("impact").addProperty("max_velocity_change", 4);
        assertFalse(restored.value().compatibleWith(TransportJson.snapshot(changed, "changed")));
        raw.getAsJsonObject("impact_sampler").addProperty("event_sequence", 41);
        var broken = TransportJson.restoreSession(raw, "broken");
        assertTrue(broken.quarantined()); assertEquals(raw, broken.raw());
    }
    @Test void dimensionCalibrationOverridesAreFrozenAlongsideTheActualConversionTable() {
        var k = TransportCalibration.DEFAULT; var e = k.environment();
        var altered = new TransportCalibration(k.version(), k.velocityChangeBonus(), k.thermalTauTicks(), k.thermalSpeedPerSecond(),
            k.lightReduction(),
            new TransportCalibration.Environment(e.base(), e.biomeScale(), e.biomeMin(), e.biomeMax(), e.solarGain(), e.contactHeat(), Map.of("test:world", 70.0)), k.motion());
        var rules = new TransportSnapshot(1, TransportProperties.NONE, TransportCapabilities.NONE, null, altered);
        var restored = TransportJson.snapshot(TransportJson.writeSnapshot(rules), "frozen");
        assertEquals(70,restored.calibration().environment().dimensionBases().get("test:world"));
        assertEquals(20,restored.calibration().environment().biomeTemperature(0));
    }
    @Test void rainCoolingHasNoCurrentFieldAndOldRulesAreIsolatedWithoutReinterpretation() {
        var raw=TransportJson.writeSnapshot(snapshot(TransportProperties.NONE));
        assertEquals(7,raw.get("format_version").getAsInt());
        assertFalse(raw.getAsJsonObject("calibration").getAsJsonObject("environment").has("rain_cooling"));
        var old=raw.deepCopy(); old.addProperty("format_version",3);
        old.getAsJsonObject("calibration").getAsJsonObject("environment").addProperty("rain_cooling",5);
        var restored=TransportJson.restoreSnapshot(old,"old-rain-rules");
        assertTrue(restored.quarantined()); assertEquals(old,restored.raw());
        var malformed=raw.deepCopy();
        malformed.getAsJsonObject("calibration").getAsJsonObject("environment").addProperty("rain_cooling",5);
        assertTrue(TransportJson.restoreSnapshot(malformed,"unexpected-field").quarantined());
    }
    @Test void endpointSamplingHasAnExplicitFrozenContractAndRejectsTheOldWindowEnvelope() {
        var rules=new TransportSnapshot(1,TransportProperties.NONE,TransportCapabilities.NONE,null,TransportCalibration.DEFAULT);
        assertEquals(10,rules.calibration().motion().sampleIntervalTicks());
        var raw=TransportJson.writeSnapshot(rules);
        assertEquals(10,raw.getAsJsonObject("calibration").getAsJsonObject("motion").get("sample_interval_ticks").getAsInt());
        assertEquals(rules.calibration(),TransportJson.snapshot(raw,"endpoint").calibration());
        raw.addProperty("format_version",4); assertTrue(TransportJson.restoreSnapshot(raw,"old-window").quarantined());
    }

    @Test void snapshotRoundTripRestoresActualTablesAndCalibrationNotOnlyVersion() {
        var p = properties("""
            {"temperature":{"min":10,"max":60,"loss":{"grace_ticks":20,"interval_ticks":20,"amount":1}},
             "aging":{"budget_ticks":100,"temperature_rates":{"breakpoints":[20,40],"rates":[0.2,0.5,1]},"loss":{"interval_ticks":20,"amount":1}}}
            """);
        var current = TransportConfiguration.abilities(JsonParser.parseString(
            "{\"cargoverse:containment\":{\"level\":1},\"cargoverse:sealing\":{\"level\":1}}"), "current").compile();
        var r = snapshot(p, current.capabilities());
        var json = TransportJson.writeSnapshot(r);
        var restored = TransportJson.restoreSnapshot(json, "saved-container.rules");
        assertFalse(restored.quarantined()); assertEquals(r, restored.value());
        assertEquals(List.of(0.0,2.0,5.0,8.0), restored.value().calibration().velocityChangeBonus());
        var altered = json.deepCopy(); altered.getAsJsonObject("calibration").getAsJsonArray("thermal_tau_ticks").set(0, new JsonPrimitive(1000));
        assertNotEquals(r, TransportJson.snapshot(altered, "altered"));
        assertEquals(1200, r.calibration().thermalTauTicks().getFirst());
    }
    @Test void unknownSaveOrSemanticsVersionsRetainOriginalFieldsForQuarantine() {
        var raw = TransportJson.writeSnapshot(snapshot(TransportProperties.NONE));
        raw.addProperty("format_version", 999); raw.addProperty("future_payload", "do-not-delete");
        var restored = TransportJson.restoreSnapshot(raw, "cargo-1.rules");
        assertTrue(restored.quarantined()); assertEquals(raw, restored.raw());
        restored.raw().remove("future_payload"); assertTrue(restored.raw().has("future_payload"));
        assertTrue(restored.error().contains("cargo-1.rules"));
        raw = TransportJson.writeSnapshot(snapshot(TransportProperties.NONE)); raw.addProperty("semantics_version", 999);
        assertTrue(TransportJson.restoreSnapshot(raw, "cargo-2.rules").quarantined());
    }
    @Test void counterStateSurvivesButOldObservationDoesNotSurviveRestart() {
        var p = new TransportProperties(null, new TransportProperties.LevelLoss(2, loss(20, 1)), null, null, null, null, null, null);
        var r = snapshot(p); var first = TransportEvaluator.observe(r, OFF, TransportEvaluator.initialize(r, at(0)), at(10), 100);
        var restored = TransportJson.restoreState(TransportJson.writeState(first.state()), r, "saved-state");
        assertFalse(restored.quarantined()); assertNull(restored.value().previous());
        assertEquals(10, restored.value().violationTimers().get(SEALING).remainderTicks());
        var baseline = TransportEvaluator.observe(r, OFF, restored.value(), at(1_000_000), 100); assertEquals(0, baseline.lostAmount());
        var next = TransportEvaluator.observe(r, OFF, baseline.state(), at(1_000_010), 100); assertEquals(1, next.lostAmount());
    }
    @Test void onlyTheDurableImpactEventSurvivesRestart() {
        var p = new TransportProperties(null, null, new TransportProperties.Impact(3, 10), null, null,
            new TransportProperties.Range(10.0, 60.0, loss(20, 1)), new TransportProperties.Range(.5,1.0,loss(20,1)), null);
        var r = snapshot(p, new TransportCapabilities(0, 2, 0, 2, 0, 0));
        var s = new TransportState(TransportInteriorState.UNKNOWN, 0, Map.of(), 42, true, at(100));
        var result = TransportJson.restoreState(TransportJson.writeState(s), r, "state");
        assertFalse(result.quarantined()); assertEquals(s.paused(), result.value());
        assertTrue(result.value().impactSettled());
    }
    @Test void badRemainderOrStateFromDifferentRulesIsQuarantined() {
        var p = new TransportProperties(null, new TransportProperties.LevelLoss(2, loss(20, 1)), null, null, null, null, null, null);
        var r = snapshot(p);
        var state = new TransportState(TransportInteriorState.UNKNOWN, 0, Map.of(SEALING, new TransportState.ViolationTimer(0, 20)), 0, false, null);
        var raw = TransportJson.writeState(state);
        assertTrue(TransportJson.restoreState(raw, r, "bad").quarantined());
        var other = snapshot(TransportProperties.NONE);
        assertTrue(TransportJson.restoreState(raw, other, "wrong-property").quarantined());
        raw = TransportJson.writeState(TransportState.EMPTY); raw.addProperty("effective_age_ticks", 123);
        assertTrue(TransportJson.restoreState(raw, other, "unexpected-age").quarantined());
    }
    @Test void identityPresentationAndReloadAreNotAllowedToRejuvenateTheModel() {
        var p = new TransportProperties(null, null, null, null, null, null, null,
            new TransportProperties.Aging(100, new TransportProperties.Rates(List.of(), List.of(.5)), loss(20, 1)));
        var r = snapshot(p); var state = new TransportState(TransportInteriorState.UNKNOWN, 50.5, Map.of(AGING, new TransportState.ViolationTimer(49.5, 0)), 0, false, null);
        var copy = TransportJson.state(TransportJson.writeState(state), r, "reload");
        assertEquals(state, copy); assertEquals(copy, copy.afterAppend()); assertEquals(copy, copy.afterPartialWithdrawal());
        assertEquals(r, TransportJson.snapshot(TransportJson.writeSnapshot(r), "reload"));
    }
    @Test void everyFirstRoundTestFixtureIsAValidStandalonePropertyObject() throws Exception {
        try (var in = getClass().getResourceAsStream("/transport-model/representative-materials.json")) {
            assertNotNull(in); var fixtures = JsonParser.parseString(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals(7, fixtures.size());
            for (var entry : fixtures.entrySet()) {
                var p = TransportJson.properties(entry.getValue().getAsJsonObject(), "fixture:" + entry.getKey());
                assertEquals(p, TransportJson.properties(TransportJson.writeProperties(p), "roundtrip"));
            }
        }
    }
}
