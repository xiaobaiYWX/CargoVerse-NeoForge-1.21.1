package cn.or15.vstrade.cargo;

import cn.or15.vstrade.physics.CargoPhysicsAdapter;
import cn.or15.vstrade.physics.CargoPhysicsSnapshotCache;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.WeakHashMap;

public final class CargoAffixScheduler {
    private static final int ENVIRONMENT_INTERVAL_TICKS = 100;
    private static final int PHYSICS_INTERVAL_TICKS = 20;
    private static final Map<ServerLevel, LevelSchedule> LEVEL_SCHEDULES = new WeakHashMap<>();

    private CargoAffixScheduler() {
    }

    public static void tick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            tickLevel(level);
        }
    }

    private static void tickLevel(ServerLevel level) {
        CargoRuntimeSavedData runtimeData = CargoRuntimeSavedData.get(level);
        CargoBoxSavedData metadataData = CargoBoxSavedData.get(level);
        LevelSchedule schedule = LEVEL_SCHEDULES.computeIfAbsent(level, ignored -> new LevelSchedule());
        long definitionRevision = CargoDefinitionReloadListener.INSTANCE.revision();
        if (schedule.runtimeVersion != runtimeData.affixScheduleVersion()
            || schedule.definitionRevision != definitionRevision) {
            schedule.rebuild(runtimeData, metadataData, definitionRevision);
        }

        long gameTime = level.getGameTime();
        schedule.processDurations(level, runtimeData, metadataData, gameTime);
        schedule.processBucket(
            level,
            runtimeData,
            metadataData,
            schedule.environmentBuckets,
            ENVIRONMENT_INTERVAL_TICKS,
            gameTime
        );
        schedule.processBucket(
            level,
            runtimeData,
            metadataData,
            schedule.physicsBuckets,
            PHYSICS_INTERVAL_TICKS,
            gameTime
        );
    }

    private static final class LevelSchedule {
        private long runtimeVersion = Long.MIN_VALUE;
        private long definitionRevision = Long.MIN_VALUE;
        private final PriorityQueue<DurationTask> durationTasks = new PriorityQueue<>(Comparator.comparingLong(DurationTask::deadline));
        private final List<List<ScheduledCargo>> environmentBuckets = buckets(ENVIRONMENT_INTERVAL_TICKS);
        private final List<List<ScheduledCargo>> physicsBuckets = buckets(PHYSICS_INTERVAL_TICKS);

        private void rebuild(CargoRuntimeSavedData runtimeData, CargoBoxSavedData metadataData, long nextDefinitionRevision) {
            durationTasks.clear();
            clearBuckets(environmentBuckets);
            clearBuckets(physicsBuckets);

            for (CargoRuntimeSavedData.Entry entry : runtimeData.scheduledAffixEntries()) {
                CargoBoxSavedData.CargoBoxEntry cargoBox = metadataData.get(entry.shipId());
                String cargoType = cargoBox == null ? "none" : cargoBox.cargoType();
                List<CompiledAffix> environment = new ArrayList<>();
                List<CompiledAffix> physics = new ArrayList<>();
                for (String affixId : CargoAffixHelper.parseAffixIds(entry.affixIdsRaw())) {
                    CargoAffixDefinition definition = CargoDefinitionReloadListener.INSTANCE
                        .getInlineAffix(entry.cargoDefinitionId(), cargoType, affixId);
                    if (definition == null) {
                        continue;
                    }
                    CargoAffixHandler handler = CargoAffixHandlers.get(definition.type());
                    if (handler == null) {
                        continue;
                    }
                    CompiledAffix compiled = new CompiledAffix(definition, handler);
                    switch (handler.category()) {
                        case DURATION -> durationTasks.add(new DurationTask(deadline(entry, definition), entry.shipId(), compiled));
                        case ENVIRONMENT -> environment.add(compiled);
                        case PHYSICS -> physics.add(compiled);
                    }
                }
                addToBucket(environmentBuckets, entry.shipId(), environment);
                addToBucket(physicsBuckets, entry.shipId(), physics);
            }

            runtimeVersion = runtimeData.affixScheduleVersion();
            definitionRevision = nextDefinitionRevision;
        }

        private void processDurations(ServerLevel level,
                                      CargoRuntimeSavedData runtimeData,
                                      CargoBoxSavedData metadataData,
                                      long gameTime) {
            while (!durationTasks.isEmpty() && durationTasks.peek().deadline() < gameTime) {
                DurationTask task = durationTasks.poll();
                CargoRuntimeSavedData.Entry entry = runtimeData.findByShipId(task.shipId());
                if (!isRunnable(entry)) {
                    continue;
                }
                CargoAffixRuntime runtime = new CargoAffixRuntime(entry);
                CargoBoxSavedData.CargoBoxEntry cargoBox = metadataData == null ? null : metadataData.get(entry.shipId());
                runAffix(level, cargoBox, runtime, task.affix(), null, 1);
                persist(level, runtimeData, metadataData, cargoBox, entry.integrity(), runtime);
            }
        }

        private void processBucket(ServerLevel level,
                                   CargoRuntimeSavedData runtimeData,
                                   CargoBoxSavedData metadataData,
                                   List<List<ScheduledCargo>> buckets,
                                   int intervalTicks,
                                   long gameTime) {
            if (metadataData == null || buckets.isEmpty()) {
                return;
            }
            int bucketIndex = (int) Math.floorMod(gameTime, (long) buckets.size());
            for (ScheduledCargo scheduled : buckets.get(bucketIndex)) {
                CargoRuntimeSavedData.Entry entry = runtimeData.findByShipId(scheduled.shipId());
                if (!isRunnable(entry)) {
                    continue;
                }
                CargoBoxSavedData.CargoBoxEntry cargoBox = metadataData.get(entry.shipId());
                if (cargoBox == null) {
                    continue;
                }
                CargoPhysicsAdapter.CargoPhysicsState physicsState = CargoPhysicsSnapshotCache
                    .get(level, entry.shipId(), cargoBox)
                    .orElse(null);
                if (physicsState == null) {
                    continue;
                }

                CargoAffixRuntime runtime = new CargoAffixRuntime(entry);
                for (CompiledAffix affix : scheduled.affixes()) {
                    runAffix(level, cargoBox, runtime, affix, physicsState, intervalTicks);
                    if (runtime.entry().isInvalid()) {
                        break;
                    }
                }
                persist(level, runtimeData, metadataData, cargoBox, entry.integrity(), runtime);
            }
        }
    }

    private static void runAffix(ServerLevel level,
                                 CargoBoxSavedData.CargoBoxEntry cargoBox,
                                 CargoAffixRuntime runtime,
                                 CompiledAffix affix,
                                 CargoPhysicsAdapter.CargoPhysicsState physicsState,
                                 int elapsedTicks) {
        CompoundTag state = runtime.getAffixState(affix.definition().id().toString());
        affix.handler().tick(level, cargoBox, runtime.entry(), affix.definition(), state, runtime, physicsState, elapsedTicks);
    }

    private static void persist(ServerLevel level,
                                CargoRuntimeSavedData runtimeData,
                                CargoBoxSavedData metadataData,
                                CargoBoxSavedData.CargoBoxEntry cargoBox,
                                double previousIntegrity,
                                CargoAffixRuntime runtime) {
        if (!runtime.changed()) {
            return;
        }
        CargoRuntimeSavedData.Entry entry = runtime.entry();
        CargoRuntimeSavedData.Entry previous = runtimeData.findByShipId(entry.shipId());
        if (previous != null && !previous.status().equalsIgnoreCase(entry.status())) {
            entry = entry.withStatusSinceEpochMillis(System.currentTimeMillis());
            runtime.updateEntry(entry);
        }
        runtimeData.putEntry(entry);
        if (metadataData != null) {
            metadataData.updateRuntimeState(entry.shipId(), entry.affixIdsRaw(), entry.status(), entry.invalidReason());
        }
        if (entry.integrity() < previousIntegrity && cargoBox != null) {
            long shipId = entry.shipId();
            CargoPhysicsSnapshotCache.get(level, shipId, cargoBox)
                .ifPresent(state -> CargoVisualEffects.flashDamage(level, shipId, cargoBox, state));
        }
    }

    private static boolean isRunnable(CargoRuntimeSavedData.Entry entry) {
        return entry != null && entry.isActive() && !entry.affixIdsRaw().isBlank();
    }

    private static long deadline(CargoRuntimeSavedData.Entry entry, CargoAffixDefinition definition) {
        CompoundTag root = entry.affixState();
        CompoundTag state = root.contains(definition.id().toString())
            ? root.getCompound(definition.id().toString())
            : new CompoundTag();
        if (state.contains("deadlineGameTime")) {
            return state.getLong("deadlineGameTime");
        }
        return saturatedAdd(entry.spawnGameTime(), Math.max(20, definition.paramAsInt("time_limit_ticks", 24000)));
    }

    private static long saturatedAdd(long left, long right) {
        if (right > 0L && left > Long.MAX_VALUE - right) {
            return Long.MAX_VALUE;
        }
        return left + right;
    }

    private static List<List<ScheduledCargo>> buckets(int count) {
        List<List<ScheduledCargo>> buckets = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            buckets.add(new ArrayList<>());
        }
        return buckets;
    }

    private static void clearBuckets(List<List<ScheduledCargo>> buckets) {
        buckets.forEach(List::clear);
    }

    private static void addToBucket(List<List<ScheduledCargo>> buckets, long shipId, List<CompiledAffix> affixes) {
        if (affixes.isEmpty()) {
            return;
        }
        int index = Math.floorMod(Long.hashCode(shipId), buckets.size());
        buckets.get(index).add(new ScheduledCargo(shipId, List.copyOf(affixes)));
    }

    private record CompiledAffix(CargoAffixDefinition definition, CargoAffixHandler handler) {
    }

    private record ScheduledCargo(long shipId, List<CompiledAffix> affixes) {
    }

    private record DurationTask(long deadline, long shipId, CompiledAffix affix) {
    }
}
