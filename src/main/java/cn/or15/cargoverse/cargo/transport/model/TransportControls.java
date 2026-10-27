package cn.or15.cargoverse.cargo.transport.model;

import static cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.Mode.*;

/** Demand-derived targets and constant device output. No world access, inventory mutation or timers. */
final class TransportControls {
    private TransportControls() {}
    record Output(Double minimum,Double maximum, double increasingPerSecond, double decreasingPerSecond) {
        static final Output OFF=new Output(null,null,0,0);
        Output(Double target,double up,double down) { this(target,target,up,down); }
        double perTick(double current,double passivePerTick) {
            if(minimum!=null && current<minimum) return increasingPerSecond/20;
            if(maximum!=null && current>maximum) return -decreasingPerSecond/20;
            // At target, consume only the output needed to oppose the passive leak, within capacity.
            if(maximum!=null && current==maximum && passivePerTick>0) return -Math.min(decreasingPerSecond/20,passivePerTick);
            if(minimum!=null && current==minimum && passivePerTick<0) return Math.min(increasingPerSecond/20,-passivePerTick);
            return 0;
        }
    }
    static Output temperature(TransportSnapshot r,TransportCapabilities.Settings s,double inside) {
        if(s.mode()==OFF || r.thermalControl()==null) return Output.OFF;
        double rate=TransportAbilityResponse.thermal(r.capabilities(),r.calibration()).activeSpeedPerSecond();
        var device=r.thermalControl();
        boolean heat=device.supportedModes().contains(HEATING) && (s.mode()==AUTOMATIC || s.mode()==HEATING);
        boolean cool=device.supportedModes().contains(COOLING) && (s.mode()==AUTOMATIC || s.mode()==COOLING);
        if(s.mode()!=AUTOMATIC) return new Output(s.target(),heat?rate:0,cool?rate:0);
        return demand(r.properties().temperature(),preferred(r.properties(),"temperature"),
            device.targetMin(),device.targetMax(),heat?rate:0,cool?rate:0);
    }
    static Output scalar(TransportSnapshot r,TransportCapabilities.Settings settings,String name,double inside,double outside) {
        if(settings.mode()==OFF || r.capabilities().declarations()==null) return Output.OFF;
        var entry=r.capabilities().declarations().get(name+"_control");
        if(entry==null) return Output.OFF;
        var c=(TransportTypes.Control)entry.parameters();
        var range=name.equals("humidity")?r.properties().humidity():r.properties().pressure();
        double min=c.minimum(),max=c.maximum();
        if(name.equals("pressure")) {
            double strength=TransportAbilityResponse.pressure(r.capabilities(),r.calibration()).maximumDifference();
            min=Math.max(min,Math.max(0,outside-strength)); max=Math.min(max,outside+strength);
            if(min>max) return Output.OFF;
        }
        String up=name.equals("humidity")?"humidifying":"pressurizing";
        String down=name.equals("humidity")?"dehumidifying":"depressurizing";
        return demand(range,preferred(r.properties(),name),min,max,
            c.directions().contains(up)?c.rate():0,c.directions().contains(down)?c.rate():0);
    }
    private static Output demand(TransportProperties.Range range,Double preferred,double min,double max,double up,double down) {
        // An unreachable target must not command movement AWAY from cargo safety/preference.
        if(preferred!=null) return new Output(Math.clamp(preferred,min,max),preferred<min?0:up,preferred>max?0:down);
        if(range==null) return Output.OFF;
        return new Output(range.min()==null?null:Math.clamp(range.min(),min,max),
            range.max()==null?null:Math.clamp(range.max(),min,max),
            range.max()!=null && range.max()<min?0:up,range.min()!=null && range.min()>max?0:down);
    }
    private static Double preferred(TransportProperties p,String name) {
        if(p.declarations()==null) return null;
        for(var entry:p.declarations().entries()) {
            if(!entry.type().slots().stream().anyMatch(slot->slot.startsWith(name+"."))
                && !(name.equals("temperature") && entry.parameters() instanceof TransportTypes.Perishable)) continue;
            var value=entry.parameters();
            Double preferred=value instanceof TransportTypes.Bound b?b.preferred()
                :value instanceof TransportTypes.Pressure pressure?pressure.preferred()
                :value instanceof TransportTypes.Perishable a?a.preferred():null;
            if(preferred!=null) return preferred;
        }
        return null;
    }
    static int light(TransportSnapshot r,TransportCapabilities.Settings settings,int outside) {
        int transmitted=TransportAbilityResponse.internalLight(r.capabilities(),r.calibration(),outside);
        if(settings.mode()==OFF || r.properties().minimumLight()==null || r.capabilities().declarations()==null) return transmitted;
        int lamp=r.capabilities().declarations().integer("internal_lighting",0);
        return Math.max(transmitted,Math.min(lamp,r.properties().minimumLight().max()));
    }
}
