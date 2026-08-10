package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import cn.or15.cargoverse.rail.CargoRailPlacementPath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Authoritative three-dimensional geometry for auto-laid cargo rail paths. */
public final class CargoRailPathSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_cargo_rail_paths";
    private static final int DATA_VERSION = 3;
    private final Map<UUID, Path> paths = new LinkedHashMap<>();
    private final Map<BlockPos, Map<UUID, Path>> pathsByNode = new LinkedHashMap<>();

    public static CargoRailPathSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(CargoRailPathSavedData::new, CargoRailPathSavedData::load), DATA_NAME);
    }

    public static CargoRailPathSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        CargoRailPathSavedData data = new CargoRailPathSavedData();
        if (tag.getInt("DataVersion") != DATA_VERSION) return data;
        ListTag list = tag.getList("Paths", Tag.TAG_COMPOUND);
        Map<BlockPos, Integer> degrees = new LinkedHashMap<>();
        Map<NodePair, Boolean> connections = new LinkedHashMap<>();
        boolean discarded = false;
        for (int i = 0; i < Math.min(list.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            Path path = Path.fromTag(list.getCompound(i));
            if (path == null || data.paths.containsKey(path.id())
                || connections.containsKey(NodePair.of(path.startNode(), path.endNode()))) {
                discarded = true;
                continue;
            }
            if (degrees.getOrDefault(path.startNode(), 0) >= CargoRailBlockEntity.MAX_ADJACENT_PATHS
                || degrees.getOrDefault(path.endNode(), 0) >= CargoRailBlockEntity.MAX_ADJACENT_PATHS) {
                discarded = true;
                continue;
            }
            data.addToIndexes(path);
            connections.put(NodePair.of(path.startNode(), path.endNode()), Boolean.TRUE);
            degrees.merge(path.startNode(), 1, Integer::sum);
            degrees.merge(path.endNode(), 1, Integer::sum);
        }
        if (discarded) data.setDirty();
        return data;
    }

    public synchronized Path add(BlockPos start, Direction startFace, BlockPos end, Direction endFace,
                                 CargoRailPlacementPath path) {
        if (path == null || paths.size() >= SavedDataLimits.MAX_ENTRIES
            || start.equals(end) || !canConnect(start) || !canConnect(end)
            || hasConnection(start, end)) return null;
        CargoRailPlacementPath.Arc arc = path.arc();
        Vec3 entry = arc == null ? path.startPoint() : arc.entry();
        Vec3 exit = arc == null ? path.endPoint() : arc.exit();
        Vec3 center = arc == null ? path.startPoint() : arc.center();
        Path stored = new Path(UUID.randomUUID(), start.immutable(), end.immutable(),
            path.startPoint(), path.endPoint(), entry, exit, center, startFace, endFace);
        addToIndexes(stored);
        setDirty();
        return stored;
    }

    public synchronized List<Path> all() { return new ArrayList<>(paths.values()); }

    public synchronized List<Path> pathsAtNode(BlockPos node) {
        Map<UUID, Path> incident = pathsByNode.get(node);
        return incident == null ? List.of() : List.copyOf(incident.values());
    }

    public synchronized boolean canConnect(BlockPos node) {
        Map<UUID, Path> incident = pathsByNode.get(node);
        return incident == null || incident.size() < CargoRailBlockEntity.MAX_ADJACENT_PATHS;
    }

    public synchronized boolean hasConnection(BlockPos first, BlockPos second) {
        for (Path path : pathsAtNode(first)) {
            if (path.startNode().equals(first) && path.endNode().equals(second)
                || path.startNode().equals(second) && path.endNode().equals(first)) return true;
        }
        return false;
    }

    public synchronized List<Path> removeNode(BlockPos pos) {
        List<Path> removed = pathsAtNode(pos);
        if (!removed.isEmpty()) {
            for (Path path : removed) removeFromIndexes(path);
            setDirty();
        }
        return removed;
    }

    private void addToIndexes(Path path) {
        paths.put(path.id(), path);
        pathsByNode.computeIfAbsent(path.startNode(), ignored -> new LinkedHashMap<>()).put(path.id(), path);
        pathsByNode.computeIfAbsent(path.endNode(), ignored -> new LinkedHashMap<>()).put(path.id(), path);
    }

    private void removeFromIndexes(Path path) {
        paths.remove(path.id());
        removeNodeIndex(path.startNode(), path.id());
        removeNodeIndex(path.endNode(), path.id());
    }

    private void removeNodeIndex(BlockPos node, UUID pathId) {
        Map<UUID, Path> incident = pathsByNode.get(node);
        if (incident == null) return;
        incident.remove(pathId);
        if (incident.isEmpty()) pathsByNode.remove(node);
    }

    @Override
    public synchronized CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", DATA_VERSION);
        ListTag list = new ListTag();
        for (Path path : paths.values()) {
            if (list.size() >= SavedDataLimits.MAX_ENTRIES) break;
            list.add(path.toTag());
        }
        tag.put("Paths", list);
        return tag;
    }

    private record NodePair(long first, long second) {
        static NodePair of(BlockPos first, BlockPos second) {
            long a = first.asLong(), b = second.asLong();
            return Long.compareUnsigned(a, b) <= 0 ? new NodePair(a, b) : new NodePair(b, a);
        }
    }

    public record Path(UUID id, BlockPos startNode, BlockPos endNode,
                       Vec3 startPoint, Vec3 endPoint, Vec3 entry, Vec3 exit, Vec3 center,
                       Direction startFace, Direction endFace) {
        public List<BlockPos> nodes() { return List.of(startNode, endNode); }
        public boolean curved() { return entry.distanceToSqr(exit) > 1.0E-8D && entry.distanceToSqr(center) > 1.0E-8D; }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Id", id);
            tag.putLong("StartNode", startNode.asLong()); tag.putLong("EndNode", endNode.asLong());
            putVec(tag, "StartPoint", startPoint); putVec(tag, "EndPoint", endPoint);
            putVec(tag, "Entry", entry); putVec(tag, "Exit", exit); putVec(tag, "Center", center);
            tag.putString("StartFace", startFace.getName()); tag.putString("EndFace", endFace.getName());
            return tag;
        }

        static Path fromTag(CompoundTag tag) {
            if (!tag.hasUUID("Id")) return null;
            Direction startFace = Direction.byName(tag.getString("StartFace"));
            Direction endFace = Direction.byName(tag.getString("EndFace"));
            Vec3 start = getVec(tag, "StartPoint"), end = getVec(tag, "EndPoint");
            Vec3 entry = getVec(tag, "Entry"), exit = getVec(tag, "Exit"), center = getVec(tag, "Center");
            if (startFace == null || endFace == null || start == null || end == null
                || entry == null || exit == null || center == null) return null;
            return new Path(tag.getUUID("Id"), BlockPos.of(tag.getLong("StartNode")),
                BlockPos.of(tag.getLong("EndNode")), start, end, entry, exit, center, startFace, endFace);
        }

        private static void putVec(CompoundTag parent, String key, Vec3 value) {
            CompoundTag tag = new CompoundTag();
            tag.putDouble("X", value.x); tag.putDouble("Y", value.y); tag.putDouble("Z", value.z);
            parent.put(key, tag);
        }

        private static Vec3 getVec(CompoundTag parent, String key) {
            if (!parent.contains(key, Tag.TAG_COMPOUND)) return null;
            CompoundTag tag = parent.getCompound(key);
            double x = tag.getDouble("X"), y = tag.getDouble("Y"), z = tag.getDouble("Z");
            return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z) ? new Vec3(x, y, z) : null;
        }
    }
}
