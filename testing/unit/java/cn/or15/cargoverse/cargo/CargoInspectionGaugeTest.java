package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.transport.model.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor.*;
import static org.junit.jupiter.api.Assertions.*;

class CargoInspectionGaugeTest {
    private static final TransportProperties.Loss LOSS=new TransportProperties.Loss(0,20,1);
    private static TransportSession session(TransportProperties p,TransportCapabilities c,TransportInteriorState inside,double age) {
        var snapshot=new TransportSnapshot(1,p,c,null,TransportCalibration.DEFAULT);
        return new TransportSession(snapshot,snapshot.defaultSettings(),
            new TransportState(inside,age,Map.of(),0,false,null),TransportImpactSampler.State.INITIAL);
    }
    @Test void lightHonoursBothBoundariesAndClimateAndDryAreStatusRows() {
        var p=new TransportProperties(new TransportProperties.DirectRequirements(null,null),
            new TransportProperties.StateConditions(null,null,new TransportProperties.Light(12,LOSS),null,null,null,
                LOSS,new TransportProperties.Light(3,LOSS),null));
        var s=session(p,TransportCapabilities.NONE,new TransportInteriorState(2,TransportInteriorState.Structure.UNKNOWN),0);
        var light=CargoInspectionGauges.create(s,LIGHT,true,0);
        assertEquals(3,light.lower());assertEquals(12,light.upper());assertFalse(light.compliant());
        var humidity=CargoInspectionGauges.create(s,HUMIDITY,true,0);
        assertNull(humidity);
        assertNull(CargoInspectionGauges.create(s,TEMPERATURE,true,0));
        assertNull(CargoInspectionGauges.create(s,PRESSURE,true,0));
    }
    @Test void impactUsesTheEffectiveCushionedLimitAndExhaustedLifetimeIsNotGreen() {
        var p=new TransportProperties(null,null,new TransportProperties.Impact(2,1),null,null,null,null,
            new TransportProperties.Aging(200,new TransportProperties.Rates(List.of(),List.of(1.0)),LOSS));
        var c=new TransportCapabilities(0,0,2,0,0,0);
        var s=session(p,c,new TransportInteriorState(null,new TransportInteriorState.Structure(6.0,null)),200);
        var impact=CargoInspectionGauges.create(s,IMPACT,true,9);
        assertEquals(7,impact.upper());assertFalse(impact.compliant());
        assertEquals(9,impact.current());assertEquals(50,impact.axisMax());
        assertEquals(CargoInspectionGauge.Kind.IMPACT,impact.kind());
        var paused=CargoInspectionGauges.create(s,IMPACT,false,9);
        assertEquals(impact,paused); // History survives stale/paused live observations.
        var life=CargoInspectionGauges.create(s,AGING,true,0);
        assertEquals(0,life.current());assertFalse(life.compliant());
    }
    @Test void invalidNumbersAndInvertedRangesCannotReachRendering() {
        assertThrows(IllegalArgumentException.class,()->new CargoInspectionGauge(CargoInspectionGauge.Kind.LIGHT,0,15,0.0,15.0,Double.NaN,""));
        assertThrows(IllegalArgumentException.class,()->new CargoInspectionGauge(CargoInspectionGauge.Kind.LIGHT,0,0,null,null,null,""));
        assertThrows(IllegalArgumentException.class,()->new CargoInspectionGauge(CargoInspectionGauge.Kind.LIGHT,0,15,10.0,5.0,7.0,""));
    }
    @Test void tiltKeepsItsFullPhysicalDomainEvenForATightCargoLimit() {
        var properties=new TransportProperties(new TransportProperties.DirectRequirements(null,null),
            new TransportProperties.StateConditions(null,null,null,null,null,null,null,null,new TransportProperties.Range(null,10.0,LOSS)));
        var inside=new TransportInteriorState(null,new TransportInteriorState.Structure(null,30.0));
        var gauge=CargoInspectionGauges.create(session(properties,TransportCapabilities.NONE,inside,0),TILT,true,0);
        assertEquals(CargoInspectionGauge.Kind.TILT,gauge.kind());assertEquals(0,gauge.axisMin());assertEquals(180,gauge.axisMax());
        assertEquals(30,gauge.current());assertEquals(10,gauge.upper());assertFalse(gauge.compliant());
    }
}
