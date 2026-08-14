package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import cn.or15.cargoverse.config.CargoVerseConfig;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

final class CargoDockingConnectorGroupManager {
    private static final Map<ServerLevel, Map<CargoDockingGroupKey, GroupRuntime>> LEVELS = new WeakHashMap<>();
    private static final Map<ServerLevel, Set<CargoDockingGroupKey>> ACTIVE_LOAD_GROUPS = new WeakHashMap<>();

    private CargoDockingConnectorGroupManager() {
    }

    static void reportRedstone(CargoDockingPortBlockEntity source, boolean powered) {
        if (!(source.getLevel() instanceof ServerLevel level)) return;
        CargoDockingGroupKey key = key(source);
        if (key == null) return;
        GroupRuntime runtime = runtime(level, key);
        cleanupPoweredSources(level, key, runtime);
        if (powered) runtime.poweredSources.add(source.getBlockPos().immutable());
        else runtime.poweredSources.remove(source.getBlockPos());
        boolean signalHigh = !runtime.poweredSources.isEmpty();
        if (signalHigh == runtime.signalHigh) return;
        runtime.signalHigh = signalHigh;
        if (!signalHigh) return;

        if (runtime.state == CargoDockingConnectorBlock.ConnectorState.CONNECTED) {
            disconnect(level, key);
        } else if (runtime.state == CargoDockingConnectorBlock.ConnectorState.SEARCHING) {
            setOff(level, key);
        } else {
            setSearching(level, key);
        }
    }

    static void synchronizeLoadedState(CargoDockingPortBlockEntity port,
                                       CargoDockingConnectorBlock.ConnectorState blockState) {
        if (!(port.getLevel() instanceof ServerLevel level)) return;
        CargoDockingGroupKey key = key(port);
        if (key == null) return;
        GroupRuntime runtime = runtime(level, key);
        if (blockState == CargoDockingConnectorBlock.ConnectorState.SEARCHING
            && runtime.state == CargoDockingConnectorBlock.ConnectorState.OFF) {
            runtime.state = CargoDockingConnectorBlock.ConnectorState.SEARCHING;
        } else if (blockState == CargoDockingConnectorBlock.ConnectorState.CONNECTED
            && runtime.state != CargoDockingConnectorBlock.ConnectorState.CONNECTED) {
            // Sable constraints are runtime objects; a persisted visual connection cannot be restored by itself.
            port.disableConnectorLocal();
        }
    }

    static boolean canPair(CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second) {
        if (!(first.getLevel() instanceof ServerLevel level) || second.getLevel() != level) return false;
        CargoDockingGroupKey firstKey = key(first);
        UUID targetStructure = structureId(second);
        if (firstKey == null || targetStructure == null || firstKey.structureId().equals(targetStructure)) return false;
        GroupRuntime firstRuntime = runtime(level, firstKey);
        return firstRuntime.peerStructure == null || firstRuntime.peerStructure.equals(targetStructure);
    }

    static void onPhysicalDock(CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second) {
        if (!(first.getLevel() instanceof ServerLevel level)) return;
        CargoDockingGroupKey firstKey = key(first);
        UUID targetStructure = structureId(second);
        if (firstKey == null || targetStructure == null) return;
        GroupRuntime firstRuntime = runtime(level, firstKey);
        firstRuntime.state = CargoDockingConnectorBlock.ConnectorState.CONNECTED;
        firstRuntime.peerStructure = targetStructure;
        firstRuntime.mainPort = first.getBlockPos().immutable();
        clearOwnership(level, firstKey, firstRuntime);
        firstRuntime.passivePort = second.getBlockPos().immutable();
        firstRuntime.supportSnapshot = CargoDockingSupportSnapshot.mainOnly(
            firstRuntime.mainPort, firstRuntime.passivePort);
        firstRuntime.nextSupportValidationTick = level.getGameTime();
        firstRuntime.loadMonitoringReadyTick = Long.MAX_VALUE;
        firstRuntime.overloadQueued = false;
        CargoDockingPortIndex.recordOwningGroup(level, firstRuntime.passivePort, firstKey);
        ACTIVE_LOAD_GROUPS.computeIfAbsent(level, ignored -> new HashSet<>()).add(firstKey);
        applyState(level, firstKey, CargoDockingConnectorBlock.ConnectorState.CONNECTED);
    }

    static void refreshSupports(CargoDockingPortBlockEntity source) {
        if (!(source.getLevel() instanceof ServerLevel level)) return;
        CargoDockingGroupKey key = key(source);
        GroupRuntime runtime = key == null ? null : runtimeIfPresent(level, key);
        if (runtime == null || runtime.state != CargoDockingConnectorBlock.ConnectorState.CONNECTED
            || !source.getBlockPos().equals(runtime.mainPort)
            || source.constraintController().isAligning()
            || level.getGameTime() < runtime.nextSupportValidationTick) return;
        CargoDockingSupportSnapshot next = CargoDockingSupportValidator.validate(
            level, key, runtime.peerStructure, runtime.mainPort, runtime.passivePort,
            runtime.supportSnapshot);
        applySupportSnapshot(level, key, runtime, next);
        runtime.nextSupportValidationTick = level.getGameTime() + 10L;
        if (runtime.loadMonitoringReadyTick == Long.MAX_VALUE) {
            runtime.loadMonitoringReadyTick = level.getGameTime()
                + CargoVerseConfig.dockingOverloadGraceTicks();
        }
    }

    static List<LoadTarget> loadTargets(ServerLevel level) {
        Set<CargoDockingGroupKey> active = ACTIVE_LOAD_GROUPS.get(level);
        if (active == null || active.isEmpty()) return List.of();
        List<LoadTarget> targets = new java.util.ArrayList<>();
        for (CargoDockingGroupKey key : Set.copyOf(active)) {
            GroupRuntime runtime = runtimeIfPresent(level, key);
            if (runtime == null) continue;
            if (runtime.state != CargoDockingConnectorBlock.ConnectorState.CONNECTED
                || runtime.overloadQueued
                || level.getGameTime() < runtime.loadMonitoringReadyTick) continue;
            CargoDockingPortBlockEntity main = find(level, runtime.mainPort);
            FixedConstraintHandle handle = main == null ? null
                : main.constraintController().currentHandle();
            int count = runtime.supportSnapshot == null
                ? 0 : runtime.supportSnapshot.validConnectorCount();
            if (handle != null && handle.isValid() && count > 0) {
                targets.add(new LoadTarget(key, runtime.peerStructure, handle, count));
            }
        }
        return List.copyOf(targets);
    }

    static boolean queueOverloadBreak(ServerLevel level, CargoDockingGroupKey key) {
        GroupRuntime runtime = runtimeIfPresent(level, key);
        if (runtime == null || runtime.overloadQueued
            || runtime.state != CargoDockingConnectorBlock.ConnectorState.CONNECTED) return false;
        runtime.overloadQueued = true;
        CargoDockingPortBlockEntity main = find(level, runtime.mainPort);
        if (main != null) main.constraintController().breakConstraint();
        return true;
    }

    static void processOverloadBreaks(ServerLevel level) {
        Set<CargoDockingGroupKey> active = ACTIVE_LOAD_GROUPS.get(level);
        if (active == null || active.isEmpty()) return;
        List<CargoDockingGroupKey> queued = new java.util.ArrayList<>();
        for (CargoDockingGroupKey key : Set.copyOf(active)) {
            GroupRuntime runtime = runtimeIfPresent(level, key);
            if (runtime != null && runtime.overloadQueued) queued.add(key);
        }
        for (CargoDockingGroupKey key : queued) {
            GroupRuntime runtime = runtimeIfPresent(level, key);
            if (runtime != null) disconnect(level, key, runtime);
        }
    }

    static int validConnectorCount(ServerLevel level, CargoDockingGroupKey key) {
        GroupRuntime runtime = runtimeIfPresent(level, key);
        return runtime == null || runtime.supportSnapshot == null
            ? 0 : runtime.supportSnapshot.validConnectorCount();
    }

    static boolean isPhysicalMain(CargoDockingPortBlockEntity port) {
        if (!(port.getLevel() instanceof ServerLevel level)) return false;
        CargoDockingGroupKey key = key(port);
        if (key == null) return false;
        GroupRuntime runtime = runtime(level, key);
        return runtime.state != CargoDockingConnectorBlock.ConnectorState.CONNECTED
            || port.getBlockPos().equals(runtime.mainPort);
    }

    static void refreshSearch(CargoDockingPortBlockEntity source) {
        if (!(source.getLevel() instanceof ServerLevel level)) return;
        CargoDockingGroupKey key = key(source);
        if (key == null) return;
        for (CargoDockingPortBlockEntity member : members(level, key)) {
            member.resetSearchTimerLocal();
        }
    }

    static void searchTimedOut(CargoDockingPortBlockEntity source) {
        if (!(source.getLevel() instanceof ServerLevel level)) return;
        CargoDockingGroupKey key = key(source);
        if (key != null && runtime(level, key).state == CargoDockingConnectorBlock.ConnectorState.SEARCHING) {
            setOff(level, key);
        }
    }

    static void groupChanged(CargoDockingPortBlockEntity port) {
        if (!(port.getLevel() instanceof ServerLevel level)) return;
        CargoDockingGroupKey oldKey = CargoDockingPortIndex.previousGroupKey(level, port.getBlockPos());
        if (oldKey != null) {
            GroupRuntime runtime = runtimeIfPresent(level, oldKey);
            if (runtime != null) {
                if (runtime.peerStructure != null) disconnect(level, oldKey, runtime);
                else setOff(level, oldKey, runtime);
            }
        }
        CargoDockingPortIndex.update(level, port);
        removeIfEmpty(level, oldKey);
    }

    static CargoDockingGroupKey removed(CargoDockingPortBlockEntity port) {
        if (!(port.getLevel() instanceof ServerLevel level)) return null;
        CargoDockingGroupKey key = CargoDockingPortIndex.previousGroupKey(level, port.getBlockPos());
        if (key == null) key = key(port);
        if (key == null) {
            CargoDockingGroupKey owner = CargoDockingPortIndex.owningGroup(level, port.getBlockPos());
            if (owner != null) disconnectIfPresent(level, owner);
            return null;
        }
        GroupRuntime runtime = runtimeIfPresent(level, key);
        if (runtime == null) return key;
        runtime.poweredSources.remove(port.getBlockPos());
        if (port.getBlockPos().equals(runtime.mainPort)) disconnect(level, key, runtime);
        return key;
    }

    static void removeIfEmpty(ServerLevel level, CargoDockingGroupKey key) {
        if (key == null || !members(level, key).isEmpty()) return;
        Map<CargoDockingGroupKey, GroupRuntime> runtimes = LEVELS.get(level);
        if (runtimes == null) return;
        GroupRuntime removed = runtimes.remove(key);
        if (removed != null) clearOwnership(level, key, removed);
        if (runtimes.isEmpty()) LEVELS.remove(level);
        Set<CargoDockingGroupKey> active = ACTIVE_LOAD_GROUPS.get(level);
        if (active != null) {
            active.remove(key);
            if (active.isEmpty()) ACTIVE_LOAD_GROUPS.remove(level);
        }
    }

    private static void setSearching(ServerLevel level, CargoDockingGroupKey key) {
        GroupRuntime runtime = runtime(level, key);
        if (runtime.peerStructure != null) disconnect(level, key);
        runtime.state = CargoDockingConnectorBlock.ConnectorState.SEARCHING;
        runtime.mainPort = null;
        applyState(level, key, CargoDockingConnectorBlock.ConnectorState.SEARCHING);
    }

    private static void setOff(ServerLevel level, CargoDockingGroupKey key) {
        setOff(level, key, runtime(level, key));
    }

    private static void setOff(ServerLevel level, CargoDockingGroupKey key, GroupRuntime runtime) {
        clearOwnership(level, key, runtime);
        runtime.state = CargoDockingConnectorBlock.ConnectorState.OFF;
        runtime.peerStructure = null;
        runtime.mainPort = null;
        for (CargoDockingPortBlockEntity member : members(level, key)) member.disableConnectorLocal();
    }

    private static void disconnect(ServerLevel level, CargoDockingGroupKey key) {
        disconnect(level, key, runtime(level, key));
    }

    private static void disconnectIfPresent(ServerLevel level, CargoDockingGroupKey key) {
        GroupRuntime runtime = runtimeIfPresent(level, key);
        if (runtime != null) disconnect(level, key, runtime);
    }

    private static void disconnect(ServerLevel level, CargoDockingGroupKey key, GroupRuntime runtime) {
        CargoDockingPortBlockEntity main = find(level, runtime.mainPort);
        if (main != null) main.clearPhysicalDockLocal();
        setOff(level, key, runtime);
    }

    private static void applyState(ServerLevel level, CargoDockingGroupKey key, CargoDockingConnectorBlock.ConnectorState state) {
        for (CargoDockingPortBlockEntity member : members(level, key)) {
            if (!member.isActiveConnectorForGroup()) continue;
            if (state == CargoDockingConnectorBlock.ConnectorState.SEARCHING) member.beginSearchLocal();
            else if (state == CargoDockingConnectorBlock.ConnectorState.CONNECTED) member.markConnectedLocal();
            else member.disableConnectorLocal();
        }
    }

    private static List<CargoDockingPortBlockEntity> members(ServerLevel level, CargoDockingGroupKey key) {
        return CargoDockingPortIndex.members(level, key);
    }

    private static CargoDockingPortBlockEntity find(ServerLevel level, BlockPos pos) {
        if (pos == null) return null;
        return level.getBlockEntity(pos) instanceof CargoDockingPortBlockEntity port ? port : null;
    }

    private static CargoDockingGroupKey key(CargoDockingPortBlockEntity port) {
        return CargoDockingGroupKey.from(port);
    }

    private static UUID structureId(CargoDockingPortBlockEntity port) {
        SubLevel subLevel = port.getLatestSubLevel();
        return subLevel == null ? null : subLevel.getUniqueId();
    }

    private static void clearOwnership(ServerLevel level, CargoDockingGroupKey key,
                                       GroupRuntime runtime) {
        Set<CargoDockingGroupKey> active = ACTIVE_LOAD_GROUPS.get(level);
        if (active != null) {
            active.remove(key);
            if (active.isEmpty()) ACTIVE_LOAD_GROUPS.remove(level);
        }
        if (runtime.supportSnapshot != null) {
            for (BlockPos passive : runtime.supportSnapshot.allPassivePorts()) {
                setPassiveVisualState(level, passive, CargoDockingPortVisualState.READY);
            }
            for (BlockPos passive : runtime.supportSnapshot.secondaryPassivePorts()) {
                CargoDockingPortIndex.clearSupportOwner(level, passive, key);
            }
            runtime.supportSnapshot = null;
        }
        if (runtime.passivePort != null) {
            CargoDockingPortIndex.clearOwningGroup(level, runtime.passivePort, key);
            runtime.passivePort = null;
        }
    }

    private static void applySupportSnapshot(ServerLevel level, CargoDockingGroupKey key,
                                             GroupRuntime runtime,
                                             CargoDockingSupportSnapshot next) {
        CargoDockingSupportSnapshot previous = runtime.supportSnapshot;
        Set<BlockPos> nextPassives = next.secondaryPassivePorts();
        Set<BlockPos> nextAllPassives = next.allPassivePorts();
        if (previous != null) {
            for (BlockPos passive : previous.allPassivePorts()) {
                if (!nextAllPassives.contains(passive)) {
                    setPassiveVisualState(level, passive, CargoDockingPortVisualState.READY);
                }
            }
            for (BlockPos passive : previous.secondaryPassivePorts()) {
                if (!nextPassives.contains(passive)) {
                    CargoDockingPortIndex.clearSupportOwner(level, passive, key);
                }
            }
        }
        for (BlockPos passive : nextPassives) {
            CargoDockingPortIndex.recordSupportOwner(level, passive, key);
        }
        for (BlockPos passive : nextAllPassives) {
            setPassiveVisualState(level, passive, CargoDockingPortVisualState.NORMAL);
        }
        runtime.supportSnapshot = next;
        for (CargoDockingPortBlockEntity member : members(level, key)) {
            member.setConnectorState(next.connectorValid(member.getBlockPos())
                ? CargoDockingConnectorBlock.ConnectorState.CONNECTED
                : CargoDockingConnectorBlock.ConnectorState.OFF);
        }
    }

    private static GroupRuntime runtime(ServerLevel level, CargoDockingGroupKey key) {
        return LEVELS.computeIfAbsent(level, ignored -> new HashMap<>())
            .computeIfAbsent(key, ignored -> new GroupRuntime());
    }

    private static void setPassiveVisualState(ServerLevel level, BlockPos pos,
                                              CargoDockingPortVisualState state) {
        CargoDockingPortBlockEntity passive = find(level, pos);
        if (passive != null && passive.isPassivePort()) passive.setPortVisualState(state);
    }

    private static GroupRuntime runtimeIfPresent(ServerLevel level, CargoDockingGroupKey key) {
        Map<CargoDockingGroupKey, GroupRuntime> runtimes = LEVELS.get(level);
        return runtimes == null ? null : runtimes.get(key);
    }

    private static void cleanupPoweredSources(ServerLevel level, CargoDockingGroupKey key, GroupRuntime runtime) {
        Set<BlockPos> members = new HashSet<>();
        for (CargoDockingPortBlockEntity port : members(level, key)) members.add(port.getBlockPos());
        runtime.poweredSources.retainAll(members);
    }

    private static final class GroupRuntime {
        private CargoDockingConnectorBlock.ConnectorState state = CargoDockingConnectorBlock.ConnectorState.OFF;
        private final Set<BlockPos> poweredSources = new HashSet<>();
        private boolean signalHigh;
        private UUID peerStructure;
        private BlockPos mainPort;
        private BlockPos passivePort;
        private CargoDockingSupportSnapshot supportSnapshot;
        private long nextSupportValidationTick;
        private long loadMonitoringReadyTick = Long.MAX_VALUE;
        private boolean overloadQueued;
    }

    record LoadTarget(CargoDockingGroupKey group, UUID peerStructure, FixedConstraintHandle handle,
                      int validConnectorCount) {
        boolean involves(UUID structureId) {
            return structureId != null && (structureId.equals(this.group.structureId())
                || structureId.equals(this.peerStructure));
        }
    }
}
