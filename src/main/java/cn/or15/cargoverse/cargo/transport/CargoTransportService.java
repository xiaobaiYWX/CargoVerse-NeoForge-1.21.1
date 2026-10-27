package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.CargoContent;
import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.transport.model.*;
import net.minecraft.server.level.ServerLevel;

/** Coordinates transient sampling and immutable business proposals; the existing repository/transaction remains authoritative. */
public final class CargoTransportService {
    private CargoTransportService() {}
    private static final ThreadLocal<Integer> TRANSFERS=ThreadLocal.withInitial(()->0);
    public static boolean inTransfer() { return TRANSFERS.get()>0; }
    public static <T> T duringTransfer(java.util.function.Supplier<T> work) {
        int depth=TRANSFERS.get(); TRANSFERS.set(depth+1);
        try { return work.get(); } finally { if(depth==0) TRANSFERS.remove(); else TRANSFERS.set(depth); }
    }
    public static TransportSnapshot rules(CargoContainerDefinition container,TransportProperties properties) {
        return new TransportSnapshot(1,properties,container.transportCapabilities(),container.thermalControl(),TransportCalibration.DEFAULT);
    }
    public static boolean compatible(CargoContainerInstance asset,CargoContainerDefinition container,TransportProperties properties) {
        return !asset.hasCargo() || asset.load().content()!=null && asset.load().content().session().compatibleWith(rules(container,properties));
    }
    /** Called only inside a positive loading proposal; no repository/inventory/wallet write here. */
    public static CargoContent prepare(ServerLevel level,CargoContainerInstance asset,CargoContent proposed,CargoContainerDefinition container) {
        var rules=rules(container,proposed.transport().properties());
        if(asset.hasCargo()) {
            var session=asset.load().content().session();
            if(!session.compatibleWith(rules)) throw new IllegalArgumentException("Transport capabilities or rules changed");
            return proposed.withSession(session);
        }
        var settings=asset.thermalSettings()!=null?asset.thermalSettings():rules.defaultSettings();
        try { rules.validate(settings); }
        catch(IllegalArgumentException noLongerSupported) {
            // Empty equipment may have retained a setting from an earlier definition. Fail safe to OFF,
            // never silently activate another mode/temperature. The committed proposal retains this setting.
            settings=new TransportCapabilities.Settings(TransportCapabilities.Mode.OFF,
                container.thermalControl()==null?0:container.thermalControl().defaults().target());
        }
        var observation=observe(level,asset,rules,TransportWorldSampler.sample(level,asset.physical(),rules.properties().tilt()!=null));
        return proposed.withSession(new TransportSession(rules,settings,TransportEvaluator.initialize(rules,settings,observation),TransportImpactSampler.State.INITIAL));
    }
    public static boolean needsUpdates(CargoContainerInstance asset) {
        if(asset==null || !asset.isActive() || !asset.hasCargo() || asset.load().isInvalid() || asset.load().content()==null) return false;
        var rules=asset.load().content().session().rules();
        return !rules.properties().equals(TransportProperties.NONE) || rules.needsPressure();
    }
    public static CargoContainerInstance environment(ServerLevel level,CargoContainerInstance asset) {
        if(!needsEnvironmentUpdates(asset)) return asset;
        var session=asset.load().content().session();
        var sample=TransportWorldSampler.sample(level,asset.physical(),session.rules().properties().tilt()!=null);
        if(sample==null) { forgetMotion(level,asset.containerId()); return withSession(asset,session.paused()); }
        var now=observe(level,asset,session.rules(),sample);
        var result=TransportEvaluator.observe(session.rules(),session.settings(),session.state(),now,asset.load().units());
        return apply(asset,result,new TransportSession(session.rules(),session.settings(),result.state(),session.impactSampler(),
            session.report().update(now.tick(),result,false)));
    }
    public static CargoContainerInstance impact(ServerLevel level,CargoContainerInstance asset) {
        if(!needsUpdates(asset) || asset.load().content().session().rules().properties().impact()==null) return asset;
        var session=asset.load().content().session(); var frame=TransportWorldSampler.sample(level,asset.physical(),false);
        if(frame==null) { forgetMotion(level,asset.containerId()); return withSession(asset,session.paused()); }
        var v=frame.velocity();
        var cached=CargoTransportMotionCache.get(level,asset); var motion=cached.window;
        motion.sample(level.getServer().overworld().getGameTime(),frame.sequence(),frame.motionKey(),v.x,v.y,v.z);
        // Safe samples, quiet timers and growing peaks stay in runtime memory. A previously
        // proposed but uncommitted hit remains replayable against the authoritative event ledger.
        if(!motion.known() || !motion.active() || session.state().impactSequence()==motion.eventSequence() && session.state().impactSettled()) return asset;
        var result=TransportEvaluator.observeImpact(session.rules(),session.state(),motion.event(),asset.load().units());
        var state=result.lostAmount()==asset.load().units()?TransportState.EMPTY:result.state().withStructure(
            new TransportInteriorState.Structure(motion.velocityChange(),session.state().interior().structure().tiltDegrees()));
        return apply(asset,result,new TransportSession(session.rules(),session.settings(),state,cached.publishCheckpoint(),
            session.report().update(motion.tick(),result,true)));
    }
    public static boolean needsEnvironmentUpdates(CargoContainerInstance asset) {
        if(!needsUpdates(asset)) return false;
        var r=asset.load().content().session().rules(); var p=r.properties();
        return p.needsTemperature() || p.needsHumidity() || r.needsPressure() || p.containment()!=null || p.sealing()!=null
            || p.waterExposure()!=null || p.lightExposure()!=null || p.minimumLight()!=null || p.tilt()!=null;
    }
    public static void onSaved(ServerLevel level,CargoContainerInstance asset) { CargoTransportMotionCache.saved(level,asset); }
    public static void forgetMotion(ServerLevel level,long id) { CargoTransportMotionCache.forget(level,id); }
    static void retainMotion(net.minecraft.server.MinecraftServer server,java.util.Set<Long> ids) { CargoTransportMotionCache.retain(server,ids); }
    /** Read-only live summary; never takes another physics sample or commits a damage proposal. */
    public static CargoContainerInstance presentation(ServerLevel level,CargoContainerInstance asset) {
        if(level==null || asset==null) return asset;
        var cached=CargoTransportMotionCache.peek(level,asset); if(cached==null) return asset;
        var window=cached.window; long tick=level.getServer().overworld().getGameTime();
        if(tick<window.tick() || tick-window.tick()>2) return asset;
        var s=asset.load().content().session();
        var old=s.report().current(TransportState.Factor.IMPACT,tick);
        var risk=!window.known()?TransportEvaluator.Risk.UNKNOWN:!window.active()?TransportEvaluator.Risk.SAFE
            :s.state().impactSequence()==window.eventSequence() && s.state().impactSettled()?TransportEvaluator.Risk.EXPOSED:TransportEvaluator.Risk.UNKNOWN;
        var report=old!=null && old.tick()==window.tick() && old.lostAmount()>0?s.report()
            :s.report().update(window.tick(),new TransportEvaluator.Evaluation(s.state(),0,java.util.Map.of(TransportState.Factor.IMPACT,risk),java.util.Map.of()),true);
        var state=s.state().withStructure(new TransportInteriorState.Structure(window.velocityChange(),s.state().interior().structure().tiltDegrees()));
        return withSession(asset,new TransportSession(s.rules(),s.settings(),state,s.impactSampler(),report));
    }
    public static CargoContainerInstance beforeTransfer(ServerLevel level,CargoContainerInstance asset) {
        return impact(level,environment(level,asset));
    }
    private static CargoContainerInstance withSession(CargoContainerInstance asset,TransportSession session) {
        if(session.equals(asset.load().content().session())) return asset;
        return asset.withLoad(asset.load().withContent(asset.load().content().withSession(session)));
    }
    private static CargoContainerInstance apply(CargoContainerInstance asset,TransportEvaluator.Evaluation result,TransportSession session) {
        CargoContent content=asset.load().content();
        if(result.lostAmount()>0) content=content.removeAmount(result.lostAmount());
        long loss = asset.transportLoss() > Long.MAX_VALUE - result.lostAmount()
            ? Long.MAX_VALUE : asset.transportLoss() + result.lostAmount();
        if(content==null) return asset.withLoad(CargoLoad.EMPTY).withTransportLoss(loss);
        return asset.withLoad(asset.load().withContent(content.withSession(session))).withTransportLoss(loss);
    }
    private static TransportObservation observe(ServerLevel level,CargoContainerInstance asset,TransportSnapshot rules,TransportWorldSampler.Sample sample) {
        long tick=level.getServer().overworld().getGameTime();
        if(sample==null) return new TransportObservation(tick,level.dimension().location()+"/unavailable/"+asset.containerId(),null,null,null,null,null,null);
        var raw=TransportEnvironmentSampler.sample(level,sample.point(),TransportEnvironmentSampler.Inputs.forRules(rules));
        return raw.observation(sample.key(),rules.calibration(),sample.moving(),null,sample.supportTiltDegrees());
    }
}
