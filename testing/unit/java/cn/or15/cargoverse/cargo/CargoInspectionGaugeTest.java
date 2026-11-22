package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.transport.model.*;
import net.minecraft.world.level.LevelHeightAccessor;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor.*;
import static org.junit.jupiter.api.Assertions.*;

class CargoInspectionGaugeTest {
    private static final TransportProperties.Loss LOSS=new TransportProperties.Loss(0,20,1);
    private static final LevelHeightAccessor WORLD_HEIGHT=LevelHeightAccessor.create(-64,384);
    private static TransportSession session(TransportProperties p,TransportCapabilities c,TransportInteriorState inside,double age) {
        var snapshot=new TransportSnapshot(1,p,c,null,TransportCalibration.DEFAULT);
        return new TransportSession(snapshot,snapshot.defaultSettings(),
            new TransportState(inside,age,Map.of(),0,false,null),TransportImpactSampler.State.INITIAL);
    }
    @Test void lightConditionsUseSeparateBoundsAndMoistureTracksWetness() {
        var p=new TransportProperties(new TransportProperties.DirectRequirements(null,null),
            new TransportProperties.StateConditions(null,null,new TransportProperties.Light(12,LOSS),null,null,null,
                LOSS,new TransportProperties.Light(3,LOSS),null));
        var s=session(p,TransportCapabilities.NONE,new TransportInteriorState(2,null),0);
        var light=CargoInspectionGauges.create(s,LIGHT,true,0,WORLD_HEIGHT,null);
        assertNull(light.lower());assertEquals(12,light.upper());assertTrue(light.compliant());
        var minimum=CargoInspectionGauges.create(s,LIGHT_LOWER,true,0,WORLD_HEIGHT,null);
        assertEquals(3,minimum.lower());assertNull(minimum.upper());assertFalse(minimum.compliant());

        var dry=new TransportObservation(0,"cargo",null,null,false,null,null,null,null,false);
        var rain=new TransportObservation(0,"cargo",null,null,null,null,null,null,null,true);
        var immersion=new TransportObservation(0,"cargo",null,null,true,null,null,null,null,false);
        var unknown=new TransportObservation(0,"cargo",null,null,null,null,null,null,null,false);
        var humidity=CargoInspectionGauges.create(s,HUMIDITY,true,0,WORLD_HEIGHT,dry);
        assertEquals(CargoInspectionGauge.Kind.HUMIDITY,humidity.kind());
        assertTrue(humidity.compliant());
        assertFalse(CargoInspectionGauges.create(s,HUMIDITY,true,0,WORLD_HEIGHT,rain).compliant());
        assertFalse(CargoInspectionGauges.create(s,HUMIDITY,true,0,WORLD_HEIGHT,immersion).compliant());
        assertNull(CargoInspectionGauges.create(s,HUMIDITY,true,0,WORLD_HEIGHT,unknown).current());
        assertNull(CargoInspectionGauges.create(s,HUMIDITY,true,0,WORLD_HEIGHT,null).current());
    }
    @Test void conflictingLightLimitsKeepSeparateGaugesAndThermalBandsRemainIllustrative() {
        var p=TransportConfiguration.conditions(com.google.gson.JsonParser.parseString("""
            {"cargoverse:light_sensitive":{"max_light":4,"loss":{"grace_ticks":0,"interval_ticks":20,"amount":1}},
             "cargoverse:requires_light":{"min_light":10,"loss":{"grace_ticks":0,"interval_ticks":20,"amount":1}},
             "cargoverse:frozen_transport":{"loss":{"grace_ticks":40,"interval_ticks":20,"amount":1}},
             "cargoverse:warm_transport":{"loss":{"grace_ticks":100,"interval_ticks":20,"amount":1}}}
            """),"cargo").compile();
        var s=session(p,TransportCapabilities.NONE,new TransportInteriorState(7,null),60);
        var weather = new TransportObservation(10,"cargo",25.0,null,null,7,null,null,null,null);
        var state = TransportEvaluator.initialize(s.rules(),s.settings(),weather);
        s=new TransportSession(s.rules(),s.settings(),state,s.impactSampler());
        var current=CargoInspectionGauges.recentObservation(s,30,true);
        assertEquals(25.0,current.climate());
        assertNull(CargoInspectionGauges.recentObservation(s,31,true));
        assertNull(CargoInspectionGauges.recentObservation(s,30,false));
        var shade=CargoInspectionGauges.create(s,LIGHT,true,0,WORLD_HEIGHT,null);
        assertNull(shade.lower()); assertEquals(4,shade.upper()); assertFalse(shade.compliant());
        var lighting=CargoInspectionGauges.create(s,LIGHT_LOWER,true,0,WORLD_HEIGHT,null);
        assertEquals(10,lighting.lower()); assertNull(lighting.upper()); assertFalse(lighting.compliant());
        var frozen=CargoInspectionGauges.create(s,FROZEN_EXPOSURE,true,0,WORLD_HEIGHT,current);
        var warm=CargoInspectionGauges.create(s,WARM_EXPOSURE,false,0,WORLD_HEIGHT,current);
        assertEquals(CargoInspectionGauge.Kind.THERMAL_REFERENCE,frozen.kind());
        assertEquals(frozen.kind(),warm.kind());
        assertEquals(10,frozen.upper());assertEquals(30,warm.lower());
        assertEquals(25.0,frozen.current());assertEquals(frozen.current(),warm.current());
    }
    @Test void climateAltitudeAndProtectionProjectFrozenLimitsWithoutNewSamples() {
        var p=TransportConfiguration.conditions(com.google.gson.JsonParser.parseString("""
            {"cargoverse:cold_sensitive":{"min_temperature":45,"loss":{"grace_ticks":0,"interval_ticks":20,"amount":1}},
             "cargoverse:heat_sensitive":{"max_temperature":30,"loss":{"grace_ticks":0,"interval_ticks":20,"amount":1}},
             "cargoverse:pressure_sensitive":{"max_y":450,"loss":{"grace_ticks":0,"interval_ticks":20,"amount":1}},
             "cargoverse:powder":{"loss":{"grace_ticks":0,"interval_ticks":20,"amount":1}},
             "cargoverse:volatile":{"loss":{"grace_ticks":0,"interval_ticks":20,"amount":1}}}
            """),"cargo").compile();
        var s=session(p,new TransportCapabilities(1,0,0,0,0,0),TransportInteriorState.UNKNOWN,0);
        var weather=new TransportObservation(0,"cargo",35.0,null,null,null,null,null,null,null);
        var cold=CargoInspectionGauges.create(s,TEMPERATURE_LOWER,true,0,WORLD_HEIGHT,weather);
        var heat=CargoInspectionGauges.create(s,TEMPERATURE_UPPER,true,0,WORLD_HEIGHT,weather);
        assertEquals(45,cold.lower());assertNull(cold.upper());assertEquals(35.0,cold.current());
        assertEquals(30,heat.upper());assertNull(heat.lower());assertEquals(cold.current(),heat.current());
        var pressure=CargoInspectionGauges.create(s,PRESSURE,true,0,WORLD_HEIGHT,null);
        assertEquals(-64,pressure.axisMin());assertEquals(450,pressure.axisMax());
        assertEquals(450,pressure.upper());assertEquals("Y",pressure.unit());
        assertNull(pressure.current());
        var containment=CargoInspectionGauges.create(s,CONTAINMENT,false,0,WORLD_HEIGHT,null);
        var sealing=CargoInspectionGauges.create(s,SEALING,false,0,WORLD_HEIGHT,null);
        assertEquals(0.75,containment.fraction(containment.current()));
        assertEquals(0.25,sealing.fraction(sealing.current()));
        assertEquals(0.5,containment.lowerFraction());
    }
    @Test void impactUsesTheEffectiveCushionedLimit() {
        var p=new TransportProperties(null,null,new TransportProperties.Impact(2,1),null,null,null,null,
            new TransportProperties.Aging(200,new TransportProperties.Rates(List.of(),List.of(1.0)),LOSS));
        var c=new TransportCapabilities(0,0,2,0,0,0);
        var s=session(p,c,TransportInteriorState.UNKNOWN,200);
        var impact=CargoInspectionGauges.create(s,IMPACT,true,9,WORLD_HEIGHT,null);
        assertEquals(7,impact.upper());assertFalse(impact.compliant());
        assertEquals(9,impact.current());assertEquals(50,impact.axisMax());
        assertEquals(CargoInspectionGauge.Kind.IMPACT,impact.kind());
        var paused=CargoInspectionGauges.create(s,IMPACT,false,9,WORLD_HEIGHT,null);
        assertEquals(impact,paused); // History survives stale/paused live observations.
        assertNull(CargoInspectionGauges.create(s,IMPACT,true,0,WORLD_HEIGHT,null).current());
        assertNull(CargoInspectionGauges.create(s,AGING,true,0,WORLD_HEIGHT,null).current());
    }
    @Test void invalidNumbersAndInvertedRangesCannotReachRendering() {
        assertThrows(IllegalArgumentException.class,()->new CargoInspectionGauge(CargoInspectionGauge.Kind.LIGHT,0,15,0.0,15.0,Double.NaN,""));
        assertThrows(IllegalArgumentException.class,()->new CargoInspectionGauge(CargoInspectionGauge.Kind.LIGHT,0,0,null,null,null,""));
        assertThrows(IllegalArgumentException.class,()->new CargoInspectionGauge(CargoInspectionGauge.Kind.LIGHT,0,15,10.0,5.0,7.0,""));
    }
    @Test void tiltKeepsItsFullPhysicalDomainEvenForATightCargoLimit() {
        var properties=new TransportProperties(new TransportProperties.DirectRequirements(null,null),
            new TransportProperties.StateConditions(null,null,null,null,null,null,null,null,new TransportProperties.Range(null,10.0,LOSS)));
        var inside=new TransportInteriorState(null,30.0);
        var gauge=CargoInspectionGauges.create(session(properties,TransportCapabilities.NONE,inside,0),TILT,true,0,WORLD_HEIGHT,null);
        assertEquals(CargoInspectionGauge.Kind.TILT,gauge.kind());assertEquals(0,gauge.axisMin());assertEquals(180,gauge.axisMax());
        assertEquals(30,gauge.current());assertEquals(10,gauge.upper());assertFalse(gauge.compliant());
    }
}
