package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.CargoContent;
import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.transport.model.*;
import net.minecraft.server.level.ServerLevel;

/** One pure proposal per observation; caller commits the returned asset through the existing authority/transaction. */
public final class CargoTransportService {
    private CargoTransportService() {}
    private static final ThreadLocal<Integer> TRANSFERS=ThreadLocal.withInitial(()->0);
    public static boolean inTransfer() { return TRANSFERS.get()>0; }
    public static <T> T duringTransfer(java.util.function.Supplier<T> work) {
        int depth=TRANSFERS.get(); TRANSFERS.set(depth+1);
        try { return work.get(); } finally { if(depth==0) TRANSFERS.remove(); else TRANSFERS.set(depth); }
    }
    public static TransportSnapshot rules(CargoContainerDefinition container,TransportProperties properties) {
        return new TransportSnapshot(1,properties,container.transportCapabilities(),container.thermalControl(),TransportCalibration.V0);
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
        var settings=asset.thermalSettings()!=null?asset.thermalSettings():container.thermalControl()==null
            ?new TransportCapabilities.Settings(TransportCapabilities.Mode.OFF,0):container.thermalControl().defaults();
        try { rules.validate(settings); }
        catch(IllegalArgumentException noLongerSupported) {
            // Empty equipment may have retained a setting from an earlier definition. Fail safe to OFF,
            // never silently activate another mode/temperature. The committed proposal retains this setting.
            settings=new TransportCapabilities.Settings(TransportCapabilities.Mode.OFF,
                container.thermalControl()==null?0:container.thermalControl().defaults().target());
        }
        var observation=observe(level,asset,rules,TransportWorldSampler.sample(level,asset.physical()));
        return proposed.withSession(new TransportSession(rules,settings,TransportEvaluator.initialize(rules,observation),TransportImpactSampler.State.INITIAL));
    }
    public static boolean needsUpdates(CargoContainerInstance asset) {
        if(asset==null || !asset.isActive() || !asset.hasCargo() || asset.load().isInvalid() || asset.load().content()==null) return false;
        var rules=asset.load().content().session().rules();
        return !rules.properties().equals(TransportProperties.NONE) || rules.needsPressure();
    }
    public static CargoContainerInstance environment(ServerLevel level,CargoContainerInstance asset) {
        if(!needsUpdates(asset)) return asset;
        var session=asset.load().content().session();
        var sample=TransportWorldSampler.sample(level,asset.physical());
        if(sample==null) return withSession(asset,session.paused());
        var now=observe(level,asset,session.rules(),sample);
        var result=TransportEvaluator.observe(session.rules(),session.settings(),session.state(),now,asset.load().units());
        return apply(asset,result,new TransportSession(session.rules(),session.settings(),result.state(),session.impactSampler()));
    }
    public static CargoContainerInstance impact(ServerLevel level,CargoContainerInstance asset) {
        if(!needsUpdates(asset) || asset.load().content().session().rules().properties().impact()==null) return asset;
        var session=asset.load().content().session(); var frame=TransportWorldSampler.sample(level,asset.physical());
        if(frame==null) return withSession(asset,session.paused());
        var v=frame.velocity(); var g=frame.gravity();
        var sample=new TransportImpactSampler.Sample(level.getServer().overworld().getGameTime(),frame.sequence(),frame.motionKey(),
            new TransportImpactSampler.Vector(v.x,v.y,v.z),new TransportImpactSampler.Vector(g.x,g.y,g.z));
        var motion=TransportImpactSampler.sample(session.impactSampler(),sample,session.rules().calibration().impulse());
        var result=TransportEvaluator.observeImpact(session.rules(),session.state(),motion.event(),asset.load().units());
        return apply(asset,result,new TransportSession(session.rules(),session.settings(),result.state(),motion.state()));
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
        if(content==null) return asset.withLoad(CargoLoad.EMPTY);
        return asset.withLoad(asset.load().withContent(content.withSession(session)));
    }
    private static TransportObservation observe(ServerLevel level,CargoContainerInstance asset,TransportSnapshot rules,TransportWorldSampler.Sample sample) {
        long tick=level.getServer().overworld().getGameTime();
        if(sample==null) return new TransportObservation(tick,level.dimension().location()+"/unavailable/"+asset.containerId(),null,null,null,null,null,null);
        var raw=TransportEnvironmentSampler.sample(level,sample.point());
        return raw.observation(sample.key(),rules.calibration(),sample.moving(),null);
    }
}
