package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.config.CargoVerseConfig;
import cn.or15.cargoverse.worldui.WorldUiController;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;

/** Per-dimension, bounded control/logistics connectivity. No in-flight inventory, chunk tickets or coordinate projection. */
public final class PlayerTradeLogisticsNetwork extends SavedData {
    public static final int MAX_NODES = 4096, MAX_ENDPOINTS = 128;
    private final Map<UUID, Network> networks = new LinkedHashMap<>();
    private final Map<BlockPos, UUID> claims = new HashMap<>();
    private final Map<Long, Set<UUID>> watchers = new HashMap<>();
    private final Map<BlockPos, UUID> permittedOwners = new HashMap<>();
    private final Set<UUID> dirty = new LinkedHashSet<>();
    private final Map<UUID, Set<BlockPos>> liveEndpoints = new HashMap<>();
    private final Map<UUID, String> faults = new HashMap<>();
    private final Set<ChunkPos> pendingChunks = new LinkedHashSet<>();
    private int indexedRange;
    private UUID rebuilding;

    public static PlayerTradeLogisticsNetwork get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(PlayerTradeLogisticsNetwork::new,
            PlayerTradeLogisticsNetwork::load), "cargoverse_player_trade_logistics");
    }
    public boolean attaching(UUID core, BlockPos endpoint) {
        var network = networks.get(core);
        return core != null && core.equals(rebuilding) && network != null && network.endpoints.containsKey(endpoint);
    }
    public boolean connected(ServerLevel level, UUID core, BlockPos endpoint) {
        // Queries also occur while chunks are being saved/unloaded. Never mutate world topology here.
        return !dirty.contains(core) && networks.containsKey(core) && liveEndpoints.getOrDefault(core, Set.of()).contains(endpoint);
    }
    public UUID ownerAt(BlockPos pos) { return claims.get(pos); }
    public int distance(ServerLevel level, UUID core, BlockPos tunnel) {
        ensureFresh(level, core);
        var network = networks.get(core);
        return network == null ? -1 : network.nodes.getOrDefault(tunnel, -1);
    }
    public void placed(ServerLevel level, BlockPos member, UUID owner) {
        var endpoint = PlayerTradeLogisticsEndpoints.resolve(level, member);
        if (endpoint instanceof PlayerTradePointBoundComponent) {
            permittedOwners.put(endpoint.getBlockPos().immutable(), owner); setDirty();
        }
        changed(level, member);
    }
    public void changed(ServerLevel level, BlockPos pos) {
        if (rebuilding != null) return;
        var affected = watchers.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
        if (affected != null) for (var core : List.copyOf(affected)) invalidate(core);
    }
    private void invalidate(UUID core) {
        dirty.add(core); liveEndpoints.remove(core);
    }
    public void chunkChanged(ServerLevel level, ChunkPos chunk) {
        pendingChunks.add(chunk);
        var affected = watchers.get(chunk.toLong());
        if (affected != null) for (var core : List.copyOf(affected)) invalidate(core);
    }
    public void tick(ServerLevel level) {
        if (rebuilding != null) return;
        if (indexedRange != CargoVerseConfig.playerTradeLogisticsRange.get()) {
            reindex(); for (var id : networks.keySet()) invalidate(id);
        }
        for (var chunk : List.copyOf(pendingChunks)) {
            pendingChunks.remove(chunk);
            var loaded = level.getChunkSource().getChunkNow(chunk.x, chunk.z);
            if (loaded instanceof net.minecraft.world.level.chunk.LevelChunk full) {
                PlayerTradeLogisticsTunnelBlock.chunkLoaded(level, full);
                for (var entity : List.copyOf(full.getBlockEntities().values())) reconcile(level, entity);
            }
        }
        for (var core : List.copyOf(dirty)) ensureFresh(level, core);
    }
    private void ensureFresh(ServerLevel level, UUID id) {
        if (id == null || rebuilding != null || !dirty.contains(id)) return;
        var network = networks.get(id);
        if (network == null) { dirty.remove(id); return; }
        if (!PlayerTradePointSavedData.get(level).contains(id)) { release(level, id, null); return; }
        if (!PlayerTradeLogisticsEndpoints.loaded(level, network.core)) return;
        var entity = level.getBlockEntity(network.core);
        if (!(entity instanceof PlayerTradePointBlockEntity core) || !id.equals(core.tradePointId()) || !core.isOpen()) {
            release(level, id, null); return;
        }
        if (!core.isAvailable()) { dirty.remove(id); return; }
        rebuild(level, core);
    }
    public String activate(PlayerTradePointBlockEntity core) {
        if (!(core.getLevel() instanceof ServerLevel level) || !core.isAvailable()) return "unregistered";
        tick(level);
        for (var member : PlayerTradeLogisticsEndpoints.coreMembers(core.getBlockPos(), core.getBlockState())) {
            var occupied = claims.get(member);
            if (occupied != null && !occupied.equals(core.tradePointId())) return "network_occupied";
        }
        if (networks.containsKey(core.tradePointId())) {
            ensureFresh(level, core.tradePointId()); return faults.getOrDefault(core.tradePointId(), "");
        }
        core.clearAllLogisticsComponents();
        core.setLogisticsActive(true);
        networks.put(core.tradePointId(), new Network(core.getBlockPos(), new LinkedHashMap<>(), new LinkedHashMap<>(), new LinkedHashSet<>(), new LinkedHashMap<>()));
        if (!rebuild(level, core)) { release(level, core.tradePointId(), core); return "network_too_large"; }
        return "";
    }
    public void resume(PlayerTradePointBlockEntity core) {
        if (!(core.getLevel() instanceof ServerLevel level)) return;
        if (core.isOpen() && networks.containsKey(core.tradePointId())) invalidate(core.tradePointId());
        else { core.setLogisticsActive(false); core.clearAllLogisticsComponents(); }
        changed(level, core.getBlockPos());
    }
    public void deactivate(PlayerTradePointBlockEntity core) {
        if (core.getLevel() instanceof ServerLevel level) release(level, core.tradePointId(), core);
    }
    private void release(ServerLevel level, UUID id, PlayerTradePointBlockEntity core) {
        var previous = networks.remove(id);
        dirty.remove(id); liveEndpoints.remove(id); faults.remove(id);
        if (core != null) { core.setLogisticsActive(false); core.clearAllLogisticsComponents(); }
        if (previous != null) {
            for (var endpoint : previous.endpoints.values()) detach(level, id, core, endpoint);
            for (var pos : previous.nodes.keySet()) updateActive(level, pos, false);
            reindex(); setDirty(); changed(level, previous.core);
        }
    }
    public boolean approve(ServerLevel level, BlockPos member, UUID player) {
        var entity = PlayerTradeLogisticsEndpoints.resolve(level, member);
        if (!(entity instanceof PlayerTradePointBoundComponent)) return false;
        var candidates = new LinkedHashSet<UUID>();
        var members = PlayerTradeLogisticsEndpoints.members(entity.getBlockPos(), entity.getBlockState());
        for (var portMember : members)
        for (var direction : Direction.Plane.HORIZONTAL) {
            if (!PlayerTradeLogisticsEndpoints.loaded(level, portMember)
                || PlayerTradeLogisticsEndpoints.resolve(level, portMember) != entity
                || !PlayerTradeLogisticsEndpoints.connects(level.getBlockState(portMember), direction)) continue;
            var pos = portMember.relative(direction);
            var shape = PlayerTradeTunnelConnections.effective(level, pos);
            if (shape == null || !shape.planarPort(direction.getOpposite())) continue;
            var id = claims.get(pos);
            if (id != null) candidates.add(id);
        }
        if (candidates.size() != 1) return false;
        UUID id = candidates.iterator().next();
        var core = PlayerTradePointSavedData.get(level).resolve(level, id);
        if (core == null || !core.ownerId().equals(player)) return false;
        permittedOwners.put(entity.getBlockPos().immutable(), player); setDirty(); invalidate(id); ensureFresh(level, id);
        return connected(level, id, entity.getBlockPos());
    }
    /** Clear stale saved UUIDs when a formerly unloaded, detached member reappears. */
    public void reconcile(ServerLevel level, net.minecraft.world.level.block.entity.BlockEntity entity) {
        if (!(entity instanceof PlayerTradePointBoundComponent component) || component.tradePointId() == null) return;
        var network = networks.get(component.tradePointId());
        BlockPos root = entity.getBlockPos();
        if (network == null || !network.endpoints.containsKey(root)) component.clearBindingFromCore(component.tradePointId());
    }
    private boolean rebuild(ServerLevel level, PlayerTradePointBlockEntity core) {
        UUID id = core.tradePointId();
        var old = networks.get(id);
        if (old == null) return false;
        rebuilding = id;
        try {
            int range = CargoVerseConfig.playerTradeLogisticsRange.get();
            var nodes = new LinkedHashMap<BlockPos, Integer>();
            var layouts = new LinkedHashMap<BlockPos, PlayerTradeTunnelShape>();
            var endpoints = new LinkedHashMap<BlockPos, Endpoint>();
            var live = new HashSet<BlockPos>();
            var liveDistances = new HashMap<BlockPos, Integer>();
            var covered = new LinkedHashSet<BlockPos>();
            var pending = new ArrayDeque<Step>();
            for (var member : PlayerTradeLogisticsEndpoints.coreMembers(core.getBlockPos(), core.getBlockState()))
                for (var direction : Direction.Plane.HORIZONTAL)
                    if (PlayerTradeLogisticsEndpoints.loaded(level, member)
                        && PlayerTradeLogisticsEndpoints.controller(member, level.getBlockState(member)).equals(core.getBlockPos())
                        && PlayerTradeLogisticsEndpoints.connects(level.getBlockState(member), direction))
                        pending.add(new Step(member.relative(direction), 1, true, member));
            while (!pending.isEmpty()) {
                var step = pending.removeFirst();
                if (step.distance > range || !PlayerTradeFacilityAccess.isStatic(level, step.pos)) continue;
                var claimed = claims.get(step.pos);
                if (claimed != null && !claimed.equals(id)) continue;
                boolean loaded = PlayerTradeLogisticsEndpoints.loaded(level, step.pos);
                if (loaded ? !(level.getBlockState(step.pos).getBlock() instanceof PlayerTradeLogisticsTunnelBlock)
                    : !old.nodes.containsKey(step.pos)) continue;
                var shape = loaded ? PlayerTradeTunnelConnections.effective(level, step.pos) : old.layouts.get(step.pos);
                if (shape == null) continue;
                var fromShape = layouts.get(step.from);
                if (fromShape == null) {
                    Direction face = Direction.fromDelta(step.from.getX() - step.pos.getX(), step.from.getY() - step.pos.getY(), step.from.getZ() - step.pos.getZ());
                    if (face == null || !shape.planarPort(face)) continue;
                } else if (!PlayerTradeTunnelConnections.linked(step.from, fromShape, step.pos, shape)) continue;
                boolean isLive = step.live && loaded;
                var distances = isLive ? liveDistances : nodes;
                if (distances.getOrDefault(step.pos, Integer.MAX_VALUE) <= step.distance) continue;
                if (isLive) liveDistances.put(step.pos, step.distance);
                nodes.merge(step.pos.immutable(), step.distance, Math::min);
                layouts.put(step.pos.immutable(), shape);
                if (nodes.size() > MAX_NODES) { liveEndpoints.remove(id); faults.put(id, "network_too_large"); dirty.remove(id); return false; }
                for (BlockPos next : PlayerTradeTunnelConnections.candidates(step.pos, shape)) {
                    pending.addLast(new Step(next, step.distance + 1, isLive, step.pos));
                    boolean neighborLoaded = PlayerTradeLogisticsEndpoints.loaded(level, next);
                    // Only flat external ports can attach devices; inclined joints never attach a terminal or branch.
                    Direction face = Direction.fromDelta(next.getX() - step.pos.getX(), next.getY() - step.pos.getY(), next.getZ() - step.pos.getZ());
                    if (face == null || !shape.planarPort(face)) continue;
                    if (!neighborLoaded) {
                        for (var endpoint : old.endpoints.values()) if (endpoint.ports.contains(next))
                            endpoints.putIfAbsent(endpoint.pos, endpoint);
                        if (old.coveredCores.contains(next)) covered.add(next);
                        continue;
                    }
                    if (!PlayerTradeLogisticsEndpoints.connects(level.getBlockState(next), face.getOpposite())) continue;
                    var entity = PlayerTradeLogisticsEndpoints.resolve(level, next);
                    if (entity instanceof PlayerTradePointBlockEntity other && !id.equals(other.tradePointId())) {
                        if (!networks.containsKey(other.tradePointId()))
                            covered.addAll(PlayerTradeLogisticsEndpoints.coreMembers(other.getBlockPos(), other.getBlockState()));
                        continue;
                    }
                    if (!(entity instanceof PlayerTradePointBoundComponent component)
                        || entity instanceof WorldUiController ui && !ui.isWorldUiStructureValid()) continue;
                    BlockPos root = entity.getBlockPos().immutable();
                    UUID occupying = claims.get(root);
                    if (occupying != null && !occupying.equals(id)) continue;
                    UUID owner = permittedOwners.get(root);
                    if (owner != null && !owner.equals(core.ownerId())) continue;
                    if (component.tradePointId() != null && !id.equals(component.tradePointId())) {
                        if (networks.containsKey(component.tradePointId())) continue;
                        component.clearBindingFromCore(component.tradePointId());
                    }
                    var endpoint = endpoints.computeIfAbsent(root, ignored -> new Endpoint(root, component.componentType(),
                        new LinkedHashSet<>()));
                    endpoint.ports.add(next.immutable());
                    if (isLive && PlayerTradeLogisticsEndpoints.loaded(level, root)) live.add(root);
                    if (endpoints.size() > MAX_ENDPOINTS) { liveEndpoints.remove(id); faults.put(id, "network_too_large"); dirty.remove(id); return false; }
                }
            }
            // A terminal or core is never traversed; only actual dedicated tunnel blocks propagate.
            var next = new Network(core.getBlockPos(), nodes, endpoints, covered, layouts);
            networks.put(id, next);
            liveEndpoints.put(id, live); faults.remove(id); dirty.remove(id);
            for (var endpoint : old.endpoints.values()) if (!endpoints.containsKey(endpoint.pos)) detach(level, id, core, endpoint);
            for (var endpoint : List.copyOf(endpoints.values())) {
                if (!PlayerTradeLogisticsEndpoints.loaded(level, endpoint.pos)) continue;
                var entity = level.getBlockEntity(endpoint.pos);
                if (!(entity instanceof PlayerTradePointBoundComponent component)) { endpoints.remove(endpoint.pos); live.remove(endpoint.pos); continue; }
                if (id.equals(component.tradePointId()) && core.hasComponentAddress(endpoint.type, endpoint.pos)) continue;
                if (id.equals(component.tradePointId())) component.clearBindingFromCore(id);
                if (!component.bindTo(core)) { endpoints.remove(endpoint.pos); live.remove(endpoint.pos); }
            }
            for (var pos : old.nodes.keySet()) if (!nodes.containsKey(pos)) updateActive(level, pos, false);
            for (var pos : nodes.keySet()) updateActive(level, pos, liveDistances.containsKey(pos));
            reindex(); setDirty(); core.logisticsChanged();
            for (var pos : old.nodes.keySet()) if (!nodes.containsKey(pos)) {
                for (var neighbor : PlayerTradeTunnelConnections.affected(pos)) {
                    var other = claims.get(neighbor);
                    if (other != null && !other.equals(id) && networks.get(other).nodes.containsKey(neighbor)) invalidate(other);
                }
            }
            return true;
        } finally { rebuilding = null; }
    }
    private void detach(ServerLevel level, UUID id, PlayerTradePointBlockEntity core, Endpoint endpoint) {
        if (core != null) core.detachLogisticsComponent(endpoint.type, endpoint.pos);
        if (endpoint.type == PlayerTradePointComponentType.VAULT_RECEIVER) PlayerTradeStorageSavedData.get(level).unbind(id, endpoint.pos);
        if (PlayerTradeLogisticsEndpoints.loaded(level, endpoint.pos)
            && level.getBlockEntity(endpoint.pos) instanceof PlayerTradePointBoundComponent component) component.clearBindingFromCore(id);
    }
    private void updateActive(ServerLevel level, BlockPos pos, boolean active) {
        if (!PlayerTradeLogisticsEndpoints.loaded(level, pos)) return;
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof PlayerTradeLogisticsTunnelBlock && state.getValue(PlayerTradeLogisticsTunnelBlock.ACTIVE) != active)
            level.setBlock(pos, state.setValue(PlayerTradeLogisticsTunnelBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
    }
    private void reindex() {
        claims.clear(); watchers.clear();
        indexedRange = CargoVerseConfig.playerTradeLogisticsRange.get();
        int radius = CargoVerseConfig.playerTradeLogisticsRange.get() + 4;
        networks.forEach((id, network) -> {
            network.nodes.keySet().forEach(pos -> claims.putIfAbsent(pos, id));
            network.coveredCores.forEach(pos -> claims.putIfAbsent(pos, id));
            network.endpoints.values().forEach(endpoint -> {
                claims.putIfAbsent(endpoint.pos, id); endpoint.ports.forEach(pos -> claims.putIfAbsent(pos, id));
            });
            for (int x = (network.core.getX() - radius) >> 4; x <= (network.core.getX() + radius) >> 4; x++)
                for (int z = (network.core.getZ() - radius) >> 4; z <= (network.core.getZ() + radius) >> 4; z++)
                    watchers.computeIfAbsent(ChunkPos.asLong(x, z), ignored -> new LinkedHashSet<>()).add(id);
        });
    }
    static PlayerTradeLogisticsNetwork load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new PlayerTradeLogisticsNetwork();
        var rows = tag.getList("Networks", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(rows.size(), 100000); i++) {
            var row = rows.getCompound(i);
            if (!row.hasUUID("Id")) continue;
            var nodes = new LinkedHashMap<BlockPos, Integer>();
            var layouts = new LinkedHashMap<BlockPos, PlayerTradeTunnelShape>();
            var nodeRows = row.getList("Nodes", Tag.TAG_COMPOUND);
            for (int n = 0; n < Math.min(nodeRows.size(), MAX_NODES); n++) {
                var node = nodeRows.getCompound(n); nodes.put(BlockPos.of(node.getLong("Pos")), Math.clamp(node.getInt("Distance"), 1, 128));
                try { layouts.put(BlockPos.of(node.getLong("Pos")), PlayerTradeTunnelShape.valueOf(node.getString("Shape").toUpperCase(java.util.Locale.ROOT))); }
                catch (IllegalArgumentException invalid) { /* Unloaded untyped nodes cannot grant a route. */ }
            }
            var endpoints = new LinkedHashMap<BlockPos, Endpoint>();
            var endpointRows = row.getList("Endpoints", Tag.TAG_COMPOUND);
            for (int n = 0; n < Math.min(endpointRows.size(), MAX_ENDPOINTS); n++) {
                var endpoint = endpointRows.getCompound(n);
                PlayerTradePointComponentType type;
                try { type = PlayerTradePointComponentType.valueOf(endpoint.getString("Type")); } catch (IllegalArgumentException invalid) { continue; }
                var ports = new LinkedHashSet<BlockPos>();
                for (long address : endpoint.getLongArray("Ports")) { if (ports.size() >= 64) break; ports.add(BlockPos.of(address)); }
                var pos = BlockPos.of(endpoint.getLong("Pos"));
                endpoints.put(pos, new Endpoint(pos, type, ports));
            }
            var covered = new LinkedHashSet<BlockPos>();
            for (long address : row.getLongArray("CoveredCores")) { if (covered.size() >= MAX_ENDPOINTS * 16) break; covered.add(BlockPos.of(address)); }
            var id = row.getUUID("Id");
            data.networks.putIfAbsent(id, new Network(BlockPos.of(row.getLong("Core")), nodes, endpoints, covered, layouts));
            data.dirty.add(id);
        }
        var permissions = tag.getList("PermittedOwners", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(permissions.size(), 100000); i++) {
            var row = permissions.getCompound(i); if (row.hasUUID("Owner")) data.permittedOwners.put(BlockPos.of(row.getLong("Pos")), row.getUUID("Owner"));
        }
        data.reindex(); return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var rows = new ListTag();
        networks.forEach((id, network) -> {
            var row = new CompoundTag(); row.putUUID("Id", id); row.putLong("Core", network.core.asLong());
            var nodes = new ListTag(); network.nodes.forEach((pos, distance) -> {
                var node = new CompoundTag(); node.putLong("Pos", pos.asLong()); node.putInt("Distance", distance);
                if (network.layouts.containsKey(pos)) node.putString("Shape", network.layouts.get(pos).getSerializedName());
                nodes.add(node);
            }); row.put("Nodes", nodes);
            var endpoints = new ListTag(); network.endpoints.values().forEach(endpoint -> {
                var value = new CompoundTag(); value.putLong("Pos", endpoint.pos.asLong()); value.putString("Type", endpoint.type.name());
                value.putLongArray("Ports", endpoint.ports.stream().mapToLong(BlockPos::asLong).toArray());
                endpoints.add(value);
            }); row.put("Endpoints", endpoints);
            row.putLongArray("CoveredCores", network.coveredCores.stream().mapToLong(BlockPos::asLong).toArray()); rows.add(row);
        }); tag.put("Networks", rows);
        var permissions = new ListTag(); permittedOwners.forEach((pos, owner) -> {
            var row = new CompoundTag(); row.putLong("Pos", pos.asLong()); row.putUUID("Owner", owner); permissions.add(row);
        }); tag.put("PermittedOwners", permissions); return tag;
    }
    private record Step(BlockPos pos, int distance, boolean live, BlockPos from) {}
    private record Endpoint(BlockPos pos, PlayerTradePointComponentType type, Set<BlockPos> ports) {}
    private record Network(BlockPos core, Map<BlockPos, Integer> nodes, Map<BlockPos, Endpoint> endpoints, Set<BlockPos> coveredCores,
                           Map<BlockPos, PlayerTradeTunnelShape> layouts) {}
}
