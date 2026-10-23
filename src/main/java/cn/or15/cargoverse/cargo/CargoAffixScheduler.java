package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsSnapshotCache;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Cached, staggered sampled environment/physics work. Time loss is settled by the authoritative item clock. */
public final class CargoAffixScheduler {
    private static final Map<MinecraftServer,Schedule> SCHEDULES=new WeakHashMap<>();
    private CargoAffixScheduler() {}
    public static void tick(MinecraftServer server) {
        if(server==null) return;
        var repository=CargoInstanceRepository.get(server.overworld());
        var schedule=SCHEDULES.computeIfAbsent(server,ignored -> new Schedule());
        if(schedule.version!=repository.affixScheduleVersion()) schedule.rebuild(repository);
        long time=server.overworld().getGameTime();
        runBucket(server,schedule.environment.get((int)(time%100)),100);
        runBucket(server,schedule.physics.get((int)(time%20)),20);
    }
    private static void runBucket(MinecraftServer server,List<Task> tasks,int elapsed) {
        for(var task:tasks) {
            var global=CargoInstanceRepository.get(server.overworld());
            var asset=global.findById(task.id());
            if(asset==null || !asset.hasCargo() || asset.load().isInvalid() || !asset.isActive()) continue;
            var physical=asset.physical();
            if(physical==null) continue;
            var dimension=ResourceLocation.tryParse(physical.dimensionId());
            ServerLevel level=dimension==null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION,dimension));
            if(level==null) continue;
            var state=CargoPhysicsSnapshotCache.get(level,asset.containerId(),physical).orElse(null);
            if(state==null) continue; // No invented offline measurements.
            var runtime=new CargoAffixRuntime(asset);
            for(var affix:task.affixes()) {
                runtime.beginObservation();
                affix.handler().tick(level,physical,runtime.asset(),affix.definition(),
                    runtime.getAffixState(affix.definition().id().toString()),runtime,state,elapsed);
                runtime.endObservation(affix.definition());
                if(runtime.load().isEmpty()) break;
            }
            if(runtime.changed()) {
                CargoInstanceRepository.get(level).save(runtime.asset());
                if(runtime.load().units()<asset.load().units()) CargoVisualEffects.flashDamage(level,asset.containerId(),physical,state);
            }
        }
    }
    private static final class Schedule {
        long version=Long.MIN_VALUE;
        final List<List<Task>> environment=buckets(100), physics=buckets(20);
        void rebuild(CargoInstanceRepository repository) {
            environment.forEach(List::clear); physics.forEach(List::clear);
            for(var asset:repository.scheduledAffixes()) {
                var env=new ArrayList<Affix>(); var phys=new ArrayList<Affix>();
                for(var id:CargoAffixHelper.parseAffixIds(asset.load().affixIdsRaw())) {
                    var definition=asset.load().affixDefinition(id);
                    if(definition==null || "time_limit".equals(definition.type())) continue;
                    var handler=CargoAffixHandlers.get(definition.type());
                    if(handler==null) continue;
                    (handler.category()==CargoAffixCategory.PHYSICS ? phys : env).add(new Affix(definition,handler));
                }
                // Time-only loads still receive a bounded periodic settlement, even without a physical structure.
                if(!env.isEmpty() || asset.load().content().clock()!=null)
                    environment.get(Math.floorMod(Long.hashCode(asset.containerId()),100)).add(new Task(asset.containerId(),List.copyOf(env)));
                if(!phys.isEmpty()) physics.get(Math.floorMod(Long.hashCode(asset.containerId()),20)).add(new Task(asset.containerId(),List.copyOf(phys)));
            }
            version=repository.affixScheduleVersion();
        }
    }
    private static List<List<Task>> buckets(int count) {
        var buckets=new ArrayList<List<Task>>(count);
        for(int i=0;i<count;i++) buckets.add(new ArrayList<>());
        return buckets;
    }
    private record Affix(CargoAffixDefinition definition,CargoAffixHandler handler) {}
    private record Task(long id,List<Affix> affixes) {}
}
