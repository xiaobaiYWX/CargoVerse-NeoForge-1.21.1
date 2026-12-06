package cn.or15.cargoverse.cargo.transport.model;

import static cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.Mode.*;

/** Demand-derived targets and constant device output. No world access, inventory mutation or timers. */
final class TransportControls {
    private TransportControls() {}
    static int light(TransportSnapshot r,TransportCapabilities.Settings settings,int outside) {
        int transmitted=TransportAbilityResponse.internalLight(r.capabilities(),r.calibration(),outside);
        if(settings.mode()==OFF || r.properties().minimumLight()==null || r.capabilities().declarations()==null) return transmitted;
        int lamp=r.capabilities().declarations().integer("internal_lighting",0);
        return Math.max(transmitted,Math.min(lamp,r.properties().minimumLight().max()));
    }
}
