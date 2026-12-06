package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.transport.model.*;
import net.minecraft.world.level.LevelHeightAccessor;
import static cn.or15.cargoverse.cargo.CargoInspectionGauge.Kind.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor;

/** Projects frozen requirements and already available readings; never samples the world. */
final class CargoInspectionGauges {
    private static final double FROZEN_REFERENCE_MAX = 10;
    private static final double WARM_REFERENCE_MIN = 30;
    private CargoInspectionGauges() {}
    static TransportObservation recentObservation(TransportSession session,long tick,boolean active) {
        var sample=session.state().previous();
        return active && sample!=null && tick>=sample.tick() && tick-sample.tick()<=TransportObservation.MAX_WINDOW_TICKS
            ? sample : null;
    }
    static CargoInspectionGauge create(TransportSession session,Factor factor,boolean known,double lastDamagingImpactSpeed,
                                       LevelHeightAccessor worldHeight,TransportObservation observation) {
        var p=session.rules().properties();var inside=session.state().interior();
        var equipment=session.rules().capabilities();
        Double temperature=observation==null?null:observation.climate();
        return switch(factor) {
            case TEMPERATURE -> temperature(TEMPERATURE,p.temperature().min(),p.temperature().max(),temperature);
            case TEMPERATURE_LOWER -> temperature(TEMPERATURE,p.coldLimit().value(),null,temperature);
            case TEMPERATURE_UPPER -> temperature(TEMPERATURE,null,p.heatLimit().value(),temperature);
            case PRESSURE -> pressure(p,worldHeight);
            case HUMIDITY -> moisture(observation==null?null:observation.wet());
            case WATER -> moisture(observation==null?null:observation.waterContact());
            case SEALING -> grade(SEALING,p.sealing(),equipment.sealingLevel());
            case CONTAINMENT -> grade(CONTAINMENT,p.containment(),equipment.containmentLevel());
            case FROZEN_EXPOSURE -> temperature(THERMAL_REFERENCE,null,FROZEN_REFERENCE_MAX,temperature);
            case WARM_EXPOSURE,AGING -> temperature(THERMAL_REFERENCE,WARM_REFERENCE_MIN,null,temperature);
            case LIGHT -> light(null,(double)p.lightExposure().max(),known?inside.light():null);
            case LIGHT_LOWER -> light((double)p.minimumLight().max(),null,known?inside.light():null);
            case TILT -> new CargoInspectionGauge(TILT,0,180,p.tilt().min(),p.tilt().max(),
                known?inside.tiltDegrees():null,"°");
            case IMPACT -> {
                double limit=TransportAbilityResponse.impactTolerance(session.rules());
                yield new CargoInspectionGauge(IMPACT,0,50,0.0,limit,
                    lastDamagingImpactSpeed>0?lastDamagingImpactSpeed:null,"m/s");
            }
        };
    }
    private static CargoInspectionGauge moisture(Boolean wet) {
        // Dial positions only; the source is a dry/wet observation and the right column shows its status.
        return new CargoInspectionGauge(HUMIDITY,0,100,20.0,55.0,wet==null?null:wet?85.0:35.0,"");
    }
    private static CargoInspectionGauge light(Double lower,Double upper,Integer current) {
        return new CargoInspectionGauge(LIGHT,0,15,lower,upper,current==null?null:current.doubleValue(),"");
    }
    private static CargoInspectionGauge temperature(CargoInspectionGauge.Kind kind,Double lower,Double upper,Double current) {
        return new CargoInspectionGauge(kind,-100,100,lower,upper,current,"TU");
    }
    private static CargoInspectionGauge pressure(TransportProperties properties,LevelHeightAccessor worldHeight) {
        var requirement=properties.pressure();
        Double lower=requirement.min(),upper=requirement.max();
        if(!properties.pressureUsesAltitude())
            return new CargoInspectionGauge(PRESSURE,0,100,percent(lower),percent(upper),null,"%");
        // Preserve out-of-build-height requirements on the dial for flight in custom dimensions.
        double min=worldHeight.getMinBuildHeight(),max=worldHeight.getMaxBuildHeight();
        if(lower!=null){min=Math.min(min,lower);max=Math.max(max,lower);}
        if(upper!=null){min=Math.min(min,upper);max=Math.max(max,upper);}
        return new CargoInspectionGauge(PRESSURE,min,max,lower,upper,null,"Y");
    }
    private static Double percent(Double ratio) { return ratio==null?null:ratio*100; }
    private static CargoInspectionGauge grade(CargoInspectionGauge.Kind kind,TransportProperties.LevelLoss requirement,int actual) {
        double required=requirement.requiredLevel();
        return new CargoInspectionGauge(kind,0,Math.max(1,required),required,null,(double)actual,"");
    }
}
