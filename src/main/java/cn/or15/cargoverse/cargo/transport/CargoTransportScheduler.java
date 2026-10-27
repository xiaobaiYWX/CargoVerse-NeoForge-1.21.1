package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import java.util.*;

/** Numerical-only runtime. Slow factors are staggered; impact uses fresh per-tick point velocity. */
public final class CargoTransportScheduler {
    private CargoTransportScheduler() {}
    private static final Map<MinecraftServer,Schedule> SCHEDULES=new WeakHashMap<>();
    public static void tick(MinecraftServer server) {
        var repository=CargoInstanceRepository.get(server.overworld());
        var schedule=SCHEDULES.computeIfAbsent(server,ignored->new Schedule());
        if(schedule.version!=repository.transportScheduleVersion()) { schedule.rebuild(repository); CargoTransportService.retainMotion(server,schedule.impacts); }
        long time=server.overworld().getGameTime();
        var ids=new LinkedHashSet<>(schedule.environment.get((int)(time%20))); ids.addAll(schedule.impacts);
        for(long id:ids) {
            var asset=CargoContainerSavedData.get(server.overworld()).get(id);
            if(!CargoTransportService.needsUpdates(asset)) continue;
            var key=asset.physical()==null?null:ResourceLocation.tryParse(asset.physical().dimensionId());
            ServerLevel level=key==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,key));
            if(level==null) {
                var paused=asset.load().content().session().paused();
                if(!paused.equals(asset.load().content().session())) repository.save(asset.withLoad(asset.load().withContent(asset.load().content().withSession(paused))));
                continue;
            }
            var updated=asset;
            if(Math.floorMod(Long.hashCode(id),20)==time%20) updated=CargoTransportService.environment(level,updated);
            updated=CargoTransportService.impact(level,updated);
            if(!updated.equals(asset)) {
                CargoInstanceRepository.get(level).save(updated);
                if(updated.load().units()<asset.load().units()) {
                    var physical=cn.or15.cargoverse.physics.CargoPhysicsSnapshotCache.get(level,id,asset.physical()).orElse(null);
                    if(physical!=null) CargoVisualEffects.flashDamage(level,id,asset.physical(),physical);
                }
            }
        }
    }
    private static final class Schedule {
        long version=Long.MIN_VALUE;
        final List<List<Long>> environment=new ArrayList<>(); final Set<Long> impacts=new LinkedHashSet<>();
        Schedule() { for(int i=0;i<20;i++) environment.add(new ArrayList<>()); }
        void rebuild(CargoInstanceRepository repository) {
            environment.forEach(List::clear); impacts.clear();
            for(var asset:repository.scheduledTransports()) {
                if(CargoTransportService.needsEnvironmentUpdates(asset)) environment.get(Math.floorMod(Long.hashCode(asset.containerId()),20)).add(asset.containerId());
                if(asset.load().content().session().rules().properties().impact()!=null) impacts.add(asset.containerId());
            }
            version=repository.transportScheduleVersion();
        }
    }
}
