package cn.or15.cargoverse.cargo.transport.model;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static cn.or15.cargoverse.cargo.transport.model.TransportEvaluator.Risk.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor.*;
import static org.junit.jupiter.api.Assertions.*;

class TransportEnvironmentControlTest {
    private static final String LOSS = "\"loss\":{\"grace_ticks\":0,\"interval_ticks\":20,\"amount\":1}";

    private static TransportSnapshot rules(String name, String fields, String abilities) {
        var properties = TransportConfiguration.conditions(
            JsonParser.parseString("{\"cargoverse:" + name + "\":{" + fields + "}}"), "test.conditions").compile();
        var equipment = TransportConfiguration.abilities(JsonParser.parseString(abilities), "test.abilities").compile();
        return new TransportSnapshot(1, properties, equipment.capabilities(), equipment.thermalControl(), TransportCalibration.DEFAULT);
    }

    private static TransportObservation at(long tick, Double climate, double altitude, Boolean rain, Boolean water) {
        return new TransportObservation(tick, "carrier", climate, null, water, 5, null, null, altitude, rain);
    }

    private static TransportEvaluator.Evaluation window(TransportSnapshot rules, Double climate, double y, boolean rain, boolean water) {
        var initial = TransportEvaluator.initialize(rules, at(0, climate, y, rain, water));
        return TransportEvaluator.observe(rules, TransportModelFixtures.OFF, initial, at(20, climate, y, rain, water), 100);
    }

    @Test void pressureUsesBothAltitudeLimitsAndOnlyPressureControlCanExemptIt() {
        String fields = "\"min_y\":-30,\"max_y\":450," + LOSS;
        var ordinary = rules("pressure_sensitive", fields, "{\"cargoverse:sealing\":{\"level\":1}}");
        assertEquals(0, window(ordinary, null, -30, false, false).lostAmount());
        assertEquals(0, window(ordinary, null, 450, false, false).lostAmount());
        assertEquals(1, window(ordinary, null, -30.01, false, false).lostAmount());
        assertEquals(1, window(ordinary, null, 450.01, false, false).lostAmount());
        assertFalse(TransportEnvironmentSampler.Inputs.forRules(ordinary).legacyPressure());
        var equipped = rules("pressure_sensitive", fields, "{\"cargoverse:pressure_control\":{}}");
        assertEquals(PROTECTED, window(equipped, null, 500, false, false).risks().get(PRESSURE));
    }

    @Test void vacuumInsulationProtectsBothClimateExtremesButThermalControlDoesNot() {
        for (String name : new String[]{"cold_sensitive", "heat_sensitive"}) {
            boolean cold = name.startsWith("cold");
            String fields = (cold ? "\"min_temperature\":20," : "\"max_temperature\":20,") + LOSS;
            double outside = cold ? 10 : 30;
            var thermal = rules(name, fields, "{\"cargoverse:thermal_control\":{}}");
            assertEquals(1, window(thermal, outside, 0, true, true).lostAmount());
            assertEquals(0, window(thermal, 20.0, 0, false, false).lostAmount());
            var insulated = rules(name, fields, "{\"cargoverse:vacuum_insulation\":{}}");
            assertTrue(TransportEnvironmentSampler.Inputs.forRules(insulated).climate());
            assertEquals(PROTECTED, window(insulated, null, 0, false, false).risks().get(cold?TEMPERATURE_LOWER:TEMPERATURE_UPPER));
        }
    }

    @Test void eitherRainOrImmersionUsesOneCounterAndOnlyWaterproofingProtects() {
        var sealed = rules("keep_dry", LOSS, "{\"cargoverse:sealing\":{\"level\":1}}");
        assertEquals(0, window(sealed, null, 0, false, false).lostAmount());
        assertEquals(1, window(sealed, null, 0, false, true).lostAmount());
        assertEquals(1, window(sealed, null, 0, true, false).lostAmount());
        assertEquals(1, window(sealed, null, 0, true, true).lostAmount());
        assertEquals(Boolean.TRUE, at(0, null, 0, true, null).wet());
        assertNull(at(0, null, 0, false, null).wet());
        var waterproof = rules("keep_dry", LOSS, "{\"cargoverse:waterproof_body\":{}}");
        assertTrue(TransportEnvironmentSampler.Inputs.forRules(waterproof).waterContact());
        assertTrue(TransportEnvironmentSampler.Inputs.forRules(waterproof).rain());
        assertEquals(PROTECTED, window(waterproof, null, 0, true, true).risks().get(HUMIDITY));
    }

    @Test void frozenAndWarmShippingAccumulateExposureOnlyWithoutThermalEquipment() {
        for (String name : new String[]{"frozen_transport", "warm_transport"}) {
            String fields = "\"loss\":{\"grace_ticks\":20,\"interval_ticks\":20,\"amount\":2}";
            var factor=name.equals("frozen_transport")?FROZEN_EXPOSURE:WARM_EXPOSURE;
            var insulated = rules(name, fields, "{\"cargoverse:vacuum_insulation\":{}}");
            var first = window(insulated, null, 0, false, false);
            assertEquals(0, first.lostAmount());
            assertEquals(0, first.state().violationTimers().get(factor).graceRemaining());
            var next = TransportEvaluator.observe(insulated, TransportModelFixtures.OFF, first.state(),
                at(40, null, 0, false, false), 100);
            assertEquals(2, next.lostAmount());
            var resumed = TransportEvaluator.observe(insulated, TransportModelFixtures.OFF, first.state().paused(),
                at(5000, null, 0, false, false), 100);
            assertEquals(first.state().violationTimers(), resumed.state().violationTimers());
            var thermal = rules(name, fields, "{\"cargoverse:thermal_control\":{}}");
            var protectedWindow = window(thermal, null, 0, false, false);
            assertEquals(PROTECTED, protectedWindow.risks().get(factor));
            assertFalse(protectedWindow.state().violationTimers().containsKey(factor));
        }
    }

    @Test void legacyFrozenRouteMigratesTheExistingExposureClock() {
        var snapshot = TransportJson.writeSnapshot(TransportModelFixtures.snapshot(TransportProperties.NONE));
        snapshot.getAsJsonObject("transport").add("registered_conditions", JsonParser.parseString("""
            {"cargoverse:frozen_transport":{
                "max_temperature":10, "preferred_target":5,
                "loss":{"grace_ticks":60,"interval_ticks":20,"amount":3}
            }}
            """));
        var rules = TransportJson.snapshot(snapshot, "legacy.snapshot");
        var state = TransportJson.state(JsonParser.parseString("""
            {"format_version":3,"internal_temperature":20,
             "effective_age_ticks":0,"impact_sequence":0,"impact_settled":false,
             "exposure_ticks":{"temperature_upper":{"grace_remaining":0,"remainder_ticks":10}}}
            """).getAsJsonObject(), rules, "legacy.state");
        assertEquals(0, state.effectiveAgeTicks());
        assertEquals(10, state.violationTimers().get(FROZEN_EXPOSURE).remainderTicks());
        assertFalse(TransportJson.writeState(state).has("internal_temperature"));
        assertEquals(state, TransportJson.state(TransportJson.writeState(state), rules, "current.state"));
    }
}
