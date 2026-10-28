package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.transport.model.*;
import static cn.or15.cargoverse.cargo.CargoInspectionGauge.Kind.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor;

/** Projects frozen requirements and already available readings; never samples the world. */
final class CargoInspectionGauges {
    private CargoInspectionGauges() {}
    static CargoInspectionGauge create(TransportSession session,Factor factor,boolean known,double peakImpactSpeed) {
        var p=session.rules().properties();var c=session.rules().capabilities();var inside=session.state().interior();
        return switch(factor) {
            case TEMPERATURE,TEMPERATURE_LOWER,TEMPERATURE_UPPER -> range(TEMPERATURE,p.temperature(),known?inside.temperature():null,-100,100,1,"TU");
            case PRESSURE -> range(PRESSURE,p.pressure(),known?inside.pressure():null,0,100,100,"%");
            case HUMIDITY -> range(HUMIDITY,p.humidity(),known?inside.humidity():null,0,100,1,"%");
            case LIGHT,LIGHT_LOWER -> new CargoInspectionGauge(LIGHT,0,15,
                p.minimumLight()==null?null:(double)p.minimumLight().max(),
                p.lightExposure()==null?null:(double)p.lightExposure().max(),
                known&&inside.light()!=null?inside.light().doubleValue():null,"");
            case SEALING -> new CargoInspectionGauge(SEALING,0,2,(double)p.sealing().requiredLevel(),2.0,(double)c.sealingLevel(),"");
            case CONTAINMENT -> new CargoInspectionGauge(CONTAINMENT,0,2,(double)p.containment().requiredLevel(),2.0,(double)c.containmentLevel(),"");
            case WATER -> new CargoInspectionGauge(SEALING,0,2,1.0,2.0,(double)c.sealingLevel(),"");
            case TILT -> range(TILT,p.tilt(),known?inside.structure().tiltDegrees():null,0,180,1,"°");
            case IMPACT -> {
                double limit=TransportAbilityResponse.impactTolerance(session.rules());
                yield new CargoInspectionGauge(IMPACT,0,50,0.0,limit,peakImpactSpeed,"m/s");
            }
            case AGING -> {
                double seconds=p.aging().budgetTicks()/20.0;
                yield new CargoInspectionGauge(LIFETIME,0,seconds,0.0,seconds,
                    known?Math.max(0,p.aging().budgetTicks()-session.state().effectiveAgeTicks())/20.0:null,"s");
            }
        };
    }
    private static CargoInspectionGauge range(CargoInspectionGauge.Kind kind,TransportProperties.Range requirement,
        Double current,double min,double max,double multiplier,String unit) {
        Double lower=requirement==null||requirement.min()==null?null:requirement.min()*multiplier;
        Double upper=requirement==null||requirement.max()==null?null:requirement.max()*multiplier;
        // Full fixed display domains. Neither cargo boundaries nor current readings change the dial.
        return new CargoInspectionGauge(kind,min,max,lower,upper,current==null?null:current*multiplier,unit);
    }
}
