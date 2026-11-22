package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoPhysicalState;
import cn.or15.cargoverse.cargo.transport.model.*;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Transient samples only, not inventory or a second loss ledger. Accessed on the server thread. */
final class CargoTransportMotionCache {
    private CargoTransportMotionCache() {}
    private static final Map<MinecraftServer,Map<Long,Entry>> CACHES=new WeakHashMap<>();
    static final class Entry {
        final TransportSnapshot rules;
        final CargoPhysicalState physical;
        final TransportImpactSampler.Samples sampler;
        private TransportImpactSampler.State source,published;
        Entry(CargoContainerInstance asset) {
            var session=asset.load().content().session();
            rules=session.rules(); physical=asset.physical(); source=session.impactSampler();
            sampler=new TransportImpactSampler.Samples(source,rules.calibration().motion(),TransportAbilityResponse.impactTolerance(rules));
        }
        boolean matches(CargoContainerInstance asset) {
            if(asset==null || !CargoTransportService.needsUpdates(asset) || asset.load().content().session().rules().properties().impact()==null) return false;
            var session=asset.load().content().session();
            // Rule identity distinguishes empty/reloaded batches even if all their values match.
            return session.rules()==rules && Objects.equals(asset.physical(),physical)
                && (session.impactSampler()==source || session.impactSampler()==published);
        }
        TransportImpactSampler.State publishCheckpoint() { return published=sampler.checkpoint(); }
    }
    static Entry get(ServerLevel level,CargoContainerInstance asset) {
        var cache=CACHES.computeIfAbsent(level.getServer(),ignored->new HashMap<>());
        var entry=cache.get(asset.containerId());
        if(entry==null || !entry.matches(asset)) { entry=new Entry(asset); cache.put(asset.containerId(),entry); }
        entry.source=asset.load().content().session().impactSampler();
        return entry;
    }
    static Entry peek(ServerLevel level,CargoContainerInstance asset) {
        var cache=CACHES.get(level.getServer()); var entry=cache==null?null:cache.get(asset.containerId());
        return entry!=null && entry.matches(asset)?entry:null;
    }
    static void saved(ServerLevel level,CargoContainerInstance asset) {
        var cache=CACHES.get(level.getServer()); if(cache==null) return;
        var entry=cache.get(asset.containerId());
        if(entry!=null) {
            if(!entry.matches(asset)) cache.remove(asset.containerId());
            else entry.source=asset.load().content().session().impactSampler();
        }
    }
    static void forget(ServerLevel level,long id) {
        var cache=CACHES.get(level.getServer()); if(cache!=null) cache.remove(id);
    }
    static void retain(MinecraftServer server,Set<Long> ids) {
        var cache=CACHES.get(server); if(cache!=null) cache.keySet().retainAll(ids);
    }
}
