package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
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
        CargoDockingPortIndex.recordOwningGroup(level, firstRuntime.passivePort, firstKey);
        applyState(level, firstKey, CargoDockingConnectorBlock.ConnectorState.CONNECTED);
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

    static void physicalDockLost(CargoDockingPortBlockEntity port) {
        if (!(port.getLevel() instanceof ServerLevel level)) return;
        CargoDockingGroupKey key = key(port);
        if (key != null) {
            disconnect(level, key);
            return;
        }
        CargoDockingGroupKey owner = CargoDockingPortIndex.owningGroup(level, port.getBlockPos());
        if (owner != null) disconnect(level, owner);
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
        if (runtime.passivePort != null) {
            CargoDockingPortIndex.clearOwningGroup(level, runtime.passivePort, key);
            runtime.passivePort = null;
        }
    }

    private static GroupRuntime runtime(ServerLevel level, CargoDockingGroupKey key) {
        return LEVELS.computeIfAbsent(level, ignored -> new HashMap<>())
            .computeIfAbsent(key, ignored -> new GroupRuntime());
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
    }
}
