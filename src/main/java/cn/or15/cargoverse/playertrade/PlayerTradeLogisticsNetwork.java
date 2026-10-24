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
    private final Map<BlockPos, Set<UUID>> interests = new HashMap<>();
    private final Map<UUID, Index> indexes = new HashMap<>();
    private final Map<BlockPos, UUID> permittedOwners = new HashMap<>();
    private final Set<UUID> dirty = new LinkedHashSet<>();
    private final Map<UUID, Long> versions = new HashMap<>();
    private final Map<UUID, Rebuild> jobs = new LinkedHashMap<>();
    private final Map<UUID, PlayerTradeLogisticsLocalRepair> localPlans = new LinkedHashMap<>();
    private final Map<UUID, PlayerTradeLogisticsTopology> topology = new HashMap<>();
    private final Map<UUID, Set<BlockPos>> edits = new HashMap<>();
    private final Set<UUID> fullOnly = new HashSet<>();
    private final Set<UUID> queue = new LinkedHashSet<>();
    private final Set<UUID> pendingActivations = new LinkedHashSet<>();
    private final Map<BlockPos, Boolean> activeUpdates = new LinkedHashMap<>();
    private final Map<UUID, Set<BlockPos>> liveEndpoints = new HashMap<>();
    private final Map<UUID, String> faults = new HashMap<>();
    private final Set<ChunkPos> pendingChunks = new LinkedHashSet<>();
    private final Set<BlockPos> pendingChanges = new HashSet<>();
    private final PlayerTradeTunnelPlacementGuard tunnelPlacements = new PlayerTradeTunnelPlacementGuard();
    private int indexedRange;
    private UUID rebuilding;
    private long changes, mergedChanges, ignoredChanges, starts, completions, discarded, failures;
    private long visits, rebuildNanos, maxSliceNanos, indexUpdates, indexEntries;
    private long localAttempts, localCompletions, localFallbacks, localVisits, fullSearches;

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
        return !Objects.equals(rebuilding, core) && !faults.containsKey(core) && networks.containsKey(core)
            && liveEndpoints.getOrDefault(core, Set.of()).contains(endpoint);
    }
    public UUID ownerAt(BlockPos pos) { return claims.get(pos); }
    int activeNetworkCount() { return networks.size(); }
    boolean isActive(UUID id) { return id != null && networks.containsKey(id); }
    boolean ownershipUnconfirmed(UUID id) { return dirty.contains(id); }
    public boolean rejectTunnelPlacement(ServerLevel level, BlockPos pos, UUID player) {
        return tunnelPlacements.placed(level, pos, player, this);
    }
    boolean tunnelPending(BlockPos pos) { return tunnelPlacements.pending(pos); }
    public void tunnelRemoved(BlockPos pos) { tunnelPlacements.removed(pos); }
    public int distance(ServerLevel level, UUID core, BlockPos tunnel) {
        var network = networks.get(core);
        return network == null || dirty.contains(core) || faults.containsKey(core) ? -1 : network.nodes.getOrDefault(tunnel, -1);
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
        changes++;
        var affected = new HashSet<>(interests.getOrDefault(pos, Set.of()));
        for (var entry : jobs.entrySet()) if (entry.getValue().observed.contains(pos)) affected.add(entry.getKey());
        for (var entry : localPlans.entrySet()) if (entry.getValue().observed.contains(pos)) affected.add(entry.getKey());
        affected.removeIf(core -> !networks.containsKey(core));
        if (affected.isEmpty()) ignoredChanges++;
        else if (!pendingChanges.add(pos.immutable())) mergedChanges++;
        else for (var core : affected) {
            if (affected.size() > 1) invalidate(core);
            else {
                if (!fullOnly.contains(core)) {
                    var batch = edits.computeIfAbsent(core, ignored -> new LinkedHashSet<>());
                    batch.add(pos.immutable());
                    if (batch.size() > PlayerTradeLogisticsLocalRepair.MAX_EDITS) { fullOnly.add(core); edits.remove(core); }
                }
                var proof = topology.get(core);
                var live = liveEndpoints.get(core);
                if (live != null) { if (proof == null) live.clear(); else proof.preserveUntouched(live, pos); }
                invalidateQueued(core);
            }
        }
    }
    private void invalidate(UUID core) {
        if (!networks.containsKey(core)) return;
        fullOnly.add(core); edits.remove(core); liveEndpoints.remove(core);
        invalidateQueued(core);
    }
    private void invalidateQueued(UUID core) {
        if (!networks.containsKey(core)) return;
        queue.add(core);
        // All neighboring events before the next slice merge into one revision.
        if (!dirty.add(core) && !jobs.containsKey(core) && !localPlans.containsKey(core)) { mergedChanges++; return; }
        versions.merge(core, 1L, Long::sum);
        if (jobs.remove(core) != null) discarded++;
        if (localPlans.remove(core) != null) discarded++;
    }
    public void chunkChanged(ServerLevel level, ChunkPos chunk) {
        pendingChunks.add(chunk);
        var affected = new HashSet<>(watchers.getOrDefault(chunk.toLong(), Set.of()));
        for (var entry : jobs.entrySet()) if (entry.getValue().observed.stream().anyMatch(
            pos -> (pos.getX() >> 4) == chunk.x && (pos.getZ() >> 4) == chunk.z)) affected.add(entry.getKey());
        for (var entry : localPlans.entrySet()) if (entry.getValue().observed.stream().anyMatch(
            pos -> (pos.getX() >> 4) == chunk.x && (pos.getZ() >> 4) == chunk.z)) affected.add(entry.getKey());
        for (var core : affected) invalidate(core);
    }
    public void tick(ServerLevel level) {
        if (rebuilding != null) return;
        prepare(level);
        var budget = PlayerTradeLogisticsBudget.get(level.getServer());
        while (budget.remaining() > 0 && workSlice(level, budget)) { /* bounded, resumable */ }
        flushBridges(level);
        // A released bridge may have re-admitted a branch; use only remaining tokens.
        while (budget.remaining() > 0 && workSlice(level, budget)) { }
    }
    /** Round-robin dimensions and networks; no dimension gets a fresh token pool. */
    public static void tickAll(net.minecraft.server.MinecraftServer server) {
        var levels = new ArrayList<ServerLevel>();
        server.getAllLevels().forEach(levels::add);
        if (!levels.isEmpty()) Collections.rotate(levels, -Math.floorMod(server.getTickCount(), levels.size()));
        for (var level : levels) get(level).prepare(level);
        var budget = PlayerTradeLogisticsBudget.get(server);
        boolean progress;
        do {
            progress = false;
            for (var level : levels) if (budget.remaining() > 0) progress |= get(level).workSlice(level, budget);
        } while (progress && budget.remaining() > 0);
        for (var level : levels) get(level).flushBridges(level);
    }
    private void prepare(ServerLevel level) {
        pendingChanges.clear();
        if (indexedRange != CargoVerseConfig.playerTradeLogisticsRange.get()) {
            indexedRange = CargoVerseConfig.playerTradeLogisticsRange.get();
            for (var id : networks.keySet()) invalidate(id);
        }
        for (var chunk : List.copyOf(pendingChunks)) {
            pendingChunks.remove(chunk);
            var loaded = level.getChunkSource().getChunkNow(chunk.x, chunk.z);
            if (loaded instanceof net.minecraft.world.level.chunk.LevelChunk full) {
                PlayerTradeLogisticsTunnelBlock.chunkLoaded(level, full);
                for (var entity : List.copyOf(full.getBlockEntities().values())) reconcile(level, entity);
            }
        }
    }
    private void flushBridges(ServerLevel level) {
        // Never decide against stale pre-cut ownership. Pending bridges are excluded
        // from every draft until the surrounding runnable rebuilds finish.
        if (!queue.isEmpty() || !jobs.isEmpty() || !localPlans.isEmpty()) return;
        tunnelPlacements.flush(level, this);
    }
    private PlayerTradePointBlockEntity coreForRebuild(ServerLevel level, UUID id) {
        var network = networks.get(id);
        if (network == null) { dirty.remove(id); return null; }
        if (!PlayerTradePointSavedData.get(level).contains(id)) { release(level, id, null); return null; }
        if (!PlayerTradeLogisticsEndpoints.loaded(level, network.core)) return null;
        var entity = level.getBlockEntity(network.core);
        if (!(entity instanceof PlayerTradePointBlockEntity core) || !id.equals(core.tradePointId()) || !core.isOpen()) {
            release(level, id, null); return null;
        }
        if (pendingActivations.contains(id)) for (var member : PlayerTradeLogisticsEndpoints.coreMembers(core.getBlockPos(), core.getBlockState())) {
            var owner = claims.get(member);
            if (owner != null && !owner.equals(id)) { rejectActivation(level, core, "network_occupied"); return null; }
        }
        return core.isAvailable() ? core : null;
    }
    private boolean workSlice(ServerLevel level, PlayerTradeLogisticsBudget budget) {
        pendingChanges.clear();
        long begin = System.nanoTime();
        int before = budget.used();
        if (!queue.isEmpty()) {
            // Unloaded or removed cores must not form an unbudgeted control loop.
            if (!budget.take()) return false;
            UUID id = queue.iterator().next(); queue.remove(id);
            var core = coreForRebuild(level, id);
            if (core != null && dirty.contains(id)) {
                int slice = 1;
                if (!jobs.containsKey(id) && !localPlans.containsKey(id)) {
                    starts++;
                    var proof = topology.get(id);
                    var changed = edits.getOrDefault(id, Set.of());
                    if (!fullOnly.contains(id) && !faults.containsKey(id) && proof != null && proof.tree
                        && !changed.isEmpty() && changed.size() <= PlayerTradeLogisticsLocalRepair.MAX_EDITS && networks.get(id).coveredCores.isEmpty()) {
                        localAttempts++; localPlans.put(id, new PlayerTradeLogisticsLocalRepair(id, networks.get(id).nodes, networks.get(id).layouts, changed, proof));
                    } else {
                        if (!fullOnly.contains(id) && !changed.isEmpty()) localFallbacks++;
                        fullOnly.add(id); jobs.put(id, fullSearch(level, core));
                    }
                }
                var plan = localPlans.get(id);
                while (plan != null && !plan.done() && slice++ < 64 && budget.take()) {
                    visits++; localVisits++; plan.step(level, this);
                }
                if (plan != null && plan.done()) {
                    localPlans.remove(id);
                    if (plan.failed) {
                        localFallbacks++; fullOnly.add(id);
                        if (plan.critical) liveEndpoints.remove(id);
                        jobs.put(id, fullSearch(level, core));
                    } else jobs.put(id, seedLocal(level, core, plan));
                }
                var job = jobs.get(id);
                if (job == null) { queue.add(id); return finishSlice(budget, before, begin); }
                while (slice++ < 64 && budget.take()) {
                    visits++;
                    if (job.local) localVisits++;
                    if (!job.step(level, core)) break;
                }
                if (job.fallbackRequested) {
                    localFallbacks++; discarded++; fullOnly.add(id); liveEndpoints.remove(id);
                    jobs.put(id, fullSearch(level, core)); queue.add(id);
                } else if (job.tooLarge) {
                    boolean activating = pendingActivations.contains(id);
                    jobs.remove(id); dirty.remove(id); pendingActivations.remove(id); failures++;
                    if (activating) rejectActivation(level, core, "network_too_large");
                    else {
                        // Keep only failure watch positions, never the oversized draft's
                        // ownership. Removing a distant excess branch must be able to retry.
                        var old = networks.get(id);
                        var observed = new HashSet<>(old.observed); observed.addAll(job.observed);
                        var retained = new Network(old.core, old.nodes, old.endpoints, old.coveredCores, old.layouts, observed);
                        networks.put(id, retained); replaceIndex(id, retained, core);
                    }
                    faults.put(id, "network_too_large");
                } else if (job.pending.isEmpty()) {
                    if (job.awaiting.stream().anyMatch(pendingActivations::contains)) queue.add(id);
                    else if (job.version == versions.getOrDefault(id, 0L) && job.claimsStillValid()) publish(level, core, job);
                    else { jobs.remove(id); discarded++; versions.merge(id, 1L, Long::sum); queue.add(id); }
                } else queue.add(id);
            } else { jobs.remove(id); localPlans.remove(id); }
        } else {
            int slice = 0;
            while (!activeUpdates.isEmpty() && slice++ < 64 && budget.take()) {
                var pos = activeUpdates.keySet().iterator().next();
                boolean desired = activeUpdates.remove(pos);
                UUID owner = claims.get(pos);
                updateActive(level, pos, desired && owner != null && !dirty.contains(owner));
            }
        }
        return finishSlice(budget, before, begin);
    }
    private boolean finishSlice(PlayerTradeLogisticsBudget budget, int before, long begin) {
        long elapsed = System.nanoTime() - begin;
        int processed = budget.used() - before;
        if (processed > 0) {
            rebuildNanos += elapsed; maxSliceNanos = Math.max(maxSliceNanos, elapsed);
            budget.recordTime(elapsed);
        }
        return processed > 0 || !queue.isEmpty();
    }
    public String activate(PlayerTradePointBlockEntity core) {
        if (!(core.getLevel() instanceof ServerLevel level) || !core.isAvailable()) return "unregistered";
        for (var member : PlayerTradeLogisticsEndpoints.coreMembers(core.getBlockPos(), core.getBlockState())) {
            var occupied = claims.get(member);
            if (occupied != null && !occupied.equals(core.tradePointId())) return "network_occupied";
        }
        if (networks.containsKey(core.tradePointId())) {
            return faults.getOrDefault(core.tradePointId(), "");
        }
        core.clearAllLogisticsComponents();
        core.setLogisticsActive(true);
        faults.remove(core.tradePointId()); pendingActivations.add(core.tradePointId());
        networks.put(core.tradePointId(), new Network(core.getBlockPos(), new LinkedHashMap<>(), new LinkedHashMap<>(), new LinkedHashSet<>(), new LinkedHashMap<>(), Set.of()));
        replaceIndex(core.tradePointId(), networks.get(core.tradePointId()), core);
        invalidate(core.tradePointId());
        tick(level);
        return faults.getOrDefault(core.tradePointId(), "");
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
        dirty.remove(id); liveEndpoints.remove(id); faults.remove(id); jobs.remove(id); queue.remove(id); versions.remove(id); pendingActivations.remove(id);
        localPlans.remove(id); topology.remove(id); edits.remove(id); fullOnly.remove(id);
        if (core != null) { core.setLogisticsActive(false); core.clearAllLogisticsComponents(); }
        if (previous != null) {
            for (var endpoint : previous.endpoints.values()) detach(level, id, core, endpoint);
            for (var pos : previous.nodes.keySet()) activeUpdates.put(pos, false);
            replaceIndex(id, null, null); setDirty(); changed(level, previous.core);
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
        permittedOwners.put(entity.getBlockPos().immutable(), player); setDirty(); invalidate(id); tick(level);
        return dirty.contains(id) || connected(level, id, entity.getBlockPos());
    }
    /** Clear stale saved UUIDs when a formerly unloaded, detached member reappears. */
    public void reconcile(ServerLevel level, net.minecraft.world.level.block.entity.BlockEntity entity) {
        if (!(entity instanceof PlayerTradePointBoundComponent component) || component.tradePointId() == null) return;
        var network = networks.get(component.tradePointId());
        BlockPos root = entity.getBlockPos();
        if (network == null || !network.endpoints.containsKey(root)) component.clearBindingFromCore(component.tradePointId());
    }
    private Rebuild fullSearch(ServerLevel level, PlayerTradePointBlockEntity core) {
        fullSearches++; return new Rebuild(level, core);
    }
    private Rebuild seedLocal(ServerLevel level, PlayerTradePointBlockEntity core, PlayerTradeLogisticsLocalRepair plan) {
        var old = networks.get(core.tradePointId());
        var selected = plan.selected; var proof = plan.proof; var changes = plan.changes;
        var shapes = plan.shapes; var observed = plan.observed;
        var job = new Rebuild(level, core); job.local = true; job.localNodes = Set.copyOf(selected);
        job.nodes.putAll(old.nodes); job.layouts.putAll(old.layouts); job.liveDistances.putAll(old.nodes);
        old.endpoints.forEach((pos, endpoint) -> job.endpoints.put(pos, new Endpoint(pos, endpoint.type, new LinkedHashSet<>(endpoint.ports))));
        proof.attachments.forEach((pos, nodes) -> job.attachments.put(pos, new HashSet<>(nodes)));
        job.live.addAll(proof.attachments.keySet()); job.observed.addAll(old.observed); job.observed.addAll(observed);
        for (var pos : selected) { job.nodes.remove(pos); job.layouts.remove(pos); job.liveDistances.remove(pos); }
        for (var endpoint : old.endpoints.keySet()) if (proof.attachments.getOrDefault(endpoint, Set.of()).stream().anyMatch(selected::contains)
            || proof.endpointMembers.getOrDefault(endpoint, Set.of(endpoint)).stream().anyMatch(changes::contains)) {
            job.endpoints.remove(endpoint); job.live.remove(endpoint); job.attachments.remove(endpoint);
        }
        for (var pos : selected) {
            var shape = shapes.get(pos);
            if (shape == null) continue;
            for (var next : PlayerTradeTunnelConnections.candidates(pos, shape)) if (job.nodes.containsKey(next)
                && PlayerTradeTunnelConnections.linked(pos, shape, next, job.layouts.get(next)))
                job.pending.add(new Step(pos, job.nodes.get(next) + 1, true, next));
        }
        return job;
    }

    private boolean activationPrecedes(UUID first, UUID second) {
        for (var id : pendingActivations) {
            if (id.equals(first)) return true;
            if (id.equals(second)) return false;
        }
        return false;
    }
    private void rejectActivation(ServerLevel level, PlayerTradePointBlockEntity core, String reason) {
        release(level, core.tradePointId(), core);
        var player = level.getServer().getPlayerList().getPlayer(core.ownerId());
        if (player != null) player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
            "message.cargoverse.player_trade_point." + reason), true);
    }
    private final class Rebuild {
        final UUID id;
        final Network old;
        final long version;
        final int range;
        final Map<BlockPos, Integer> nodes = new LinkedHashMap<>(), liveDistances = new HashMap<>();
        final Map<BlockPos, PlayerTradeTunnelShape> layouts = new LinkedHashMap<>();
        final Map<BlockPos, Endpoint> endpoints = new LinkedHashMap<>();
        final Map<BlockPos, UUID> blocked = new HashMap<>();
        final Map<BlockPos, Set<BlockPos>> attachments = new HashMap<>();
        final Set<UUID> awaiting = new HashSet<>(), superseded = new HashSet<>();
        final Set<BlockPos> live = new HashSet<>(), covered = new LinkedHashSet<>(), observed = new HashSet<>(), expanded = new HashSet<>();
        final ArrayDeque<Step> pending = new ArrayDeque<>();
        boolean tooLarge;
        boolean local, fallbackRequested;
        Set<BlockPos> localNodes = Set.of();

        Rebuild(ServerLevel level, PlayerTradePointBlockEntity core) {
            id = core.tradePointId(); old = networks.get(id);
            version = versions.getOrDefault(id, 0L);
            range = CargoVerseConfig.playerTradeLogisticsRange.get();
            for (var member : PlayerTradeLogisticsEndpoints.coreMembers(core.getBlockPos(), core.getBlockState())) {
                observe(member);
                for (var direction : Direction.Plane.HORIZONTAL)
                    if (PlayerTradeLogisticsEndpoints.loaded(level, member)
                        && PlayerTradeLogisticsEndpoints.controller(member, level.getBlockState(member)).equals(core.getBlockPos())
                        && PlayerTradeLogisticsEndpoints.connects(level.getBlockState(member), direction))
                        pending.add(new Step(member.relative(direction), 1, true, member));
            }
        }
        private void observe(BlockPos pos) {
            if (!expanded.add(pos)) return;
            observed.addAll(PlayerTradeTunnelConnections.affected(pos));
            observed.add(pos.above());
        }
        boolean step(ServerLevel level, PlayerTradePointBlockEntity core) {
            if (pending.isEmpty()) return false;
            var step = pending.removeFirst();
            if (step.distance > range) return true;
            observed.add(step.pos);
            if (tunnelPlacements.pending(step.pos) || !PlayerTradeFacilityAccess.isStatic(level, step.pos)) return true;
            var claimed = claims.get(step.pos);
            if (claimed != null && !claimed.equals(id)) {
                if (local) { fallbackRequested = true; return false; }
                blocked.put(step.pos, claimed); return true;
            }
            boolean loaded = PlayerTradeLogisticsEndpoints.loaded(level, step.pos);
            if (loaded ? !(level.getBlockState(step.pos).getBlock() instanceof PlayerTradeLogisticsTunnelBlock)
                : !old.nodes.containsKey(step.pos)) return true;
            if (local && !localNodes.contains(step.pos) && !old.nodes.containsKey(step.pos)) { fallbackRequested = true; return false; }
            observe(step.pos);
            var shape = loaded ? PlayerTradeTunnelConnections.effective(level, step.pos) : old.layouts.get(step.pos);
            if (shape == null) return true;
            var fromShape = layouts.get(step.from);
            if (fromShape == null) {
                Direction face = Direction.fromDelta(step.from.getX() - step.pos.getX(), step.from.getY() - step.pos.getY(), step.from.getZ() - step.pos.getZ());
                if (face == null || !shape.planarPort(face)) return true;
            } else if (!PlayerTradeTunnelConnections.linked(step.from, fromShape, step.pos, shape)) return true;
            boolean isLive = step.live && loaded;
            var distances = isLive ? liveDistances : nodes;
            if (distances.getOrDefault(step.pos, Integer.MAX_VALUE) <= step.distance) return true;
            if (isLive) liveDistances.put(step.pos, step.distance);
            nodes.merge(step.pos.immutable(), step.distance, Math::min);
            layouts.put(step.pos.immutable(), shape);
            if (nodes.size() > MAX_NODES) { tooLarge = true; return false; }
            for (BlockPos next : PlayerTradeTunnelConnections.candidates(step.pos, shape)) {
                pending.addLast(new Step(next, step.distance + 1, isLive, step.pos));
                boolean neighborLoaded = PlayerTradeLogisticsEndpoints.loaded(level, next);
                Direction face = Direction.fromDelta(next.getX() - step.pos.getX(), next.getY() - step.pos.getY(), next.getZ() - step.pos.getZ());
                if (face == null || !shape.planarPort(face)) continue;
                if (!neighborLoaded) {
                    for (var endpoint : old.endpoints.values()) if (endpoint.ports.contains(next))
                        endpoints.computeIfAbsent(endpoint.pos, ignored -> new Endpoint(endpoint.pos, endpoint.type, new LinkedHashSet<>(endpoint.ports)));
                    if (old.coveredCores.contains(next)) covered.add(next);
                    continue;
                }
                if (!PlayerTradeLogisticsEndpoints.connects(level.getBlockState(next), face.getOpposite())) continue;
                var entity = PlayerTradeLogisticsEndpoints.resolve(level, next);
                if (entity instanceof PlayerTradePointBlockEntity other && !id.equals(other.tradePointId())) {
                    if (local) { fallbackRequested = true; return false; }
                    if (!networks.containsKey(other.tradePointId())
                        || pendingActivations.contains(other.tradePointId()) && activationPrecedes(id, other.tradePointId())) {
                        covered.addAll(PlayerTradeLogisticsEndpoints.coreMembers(other.getBlockPos(), other.getBlockState()));
                        if (pendingActivations.contains(other.tradePointId())) superseded.add(other.tradePointId());
                    } else if (pendingActivations.contains(id) && pendingActivations.contains(other.tradePointId())) awaiting.add(other.tradePointId());
                    continue;
                }
                if (!(entity instanceof PlayerTradePointBoundComponent component)
                    || entity instanceof WorldUiController ui && !ui.isWorldUiStructureValid()) continue;
                BlockPos root = entity.getBlockPos().immutable();
                for (var member : PlayerTradeLogisticsEndpoints.members(root, entity.getBlockState())) observe(member);
                UUID occupying = claims.get(root);
                if (occupying != null && !occupying.equals(id)) { blocked.put(root, occupying); continue; }
                UUID owner = permittedOwners.get(root);
                if (owner != null && !owner.equals(core.ownerId())) continue;
                if (component.tradePointId() != null && !id.equals(component.tradePointId()) && networks.containsKey(component.tradePointId())) continue;
                var endpoint = endpoints.computeIfAbsent(root, ignored -> new Endpoint(root, component.componentType(), new LinkedHashSet<>()));
                endpoint.ports.add(next.immutable());
                if (isLive && PlayerTradeLogisticsEndpoints.loaded(level, root)) {
                    live.add(root); attachments.computeIfAbsent(root, ignored -> new HashSet<>()).add(step.pos);
                }
                if (endpoints.size() > MAX_ENDPOINTS) { tooLarge = true; return false; }
            }
            return true;
        }
        boolean claimsStillValid() {
            if (range != CargoVerseConfig.playerTradeLogisticsRange.get()) return false;
            for (var entry : blocked.entrySet()) if (!entry.getValue().equals(claims.get(entry.getKey()))) return false;
            for (var pos : nodes.keySet()) {
                var owner = claims.get(pos);
                if (owner != null && !owner.equals(id)) return false;
            }
            for (var endpoint : endpoints.values()) {
                var owner = claims.get(endpoint.pos);
                if (owner != null && !owner.equals(id)) return false;
            }
            for (var pos : covered) {
                var owner = claims.get(pos);
                if (owner != null && !owner.equals(id)) return false;
            }
            return true;
        }
    }
    private void publish(ServerLevel level, PlayerTradePointBlockEntity core, Rebuild job) {
        UUID id = job.id;
        var old = job.old;
        rebuilding = id;
        try {
            var observed = job.local ? new HashSet<BlockPos>() : job.observed;
            var next = new Network(core.getBlockPos(), job.nodes, job.endpoints, job.covered, job.layouts, observed);
            networks.put(id, next);
            // Bind callbacks may ask connected(); only this synchronous publication is allowed.
            liveEndpoints.put(id, job.live);
            for (var endpoint : old.endpoints.values()) if (!job.endpoints.containsKey(endpoint.pos)) detach(level, id, core, endpoint);
            for (var endpoint : List.copyOf(job.endpoints.values())) {
                if (!PlayerTradeLogisticsEndpoints.loaded(level, endpoint.pos)) continue;
                var entity = level.getBlockEntity(endpoint.pos);
                if (!(entity instanceof PlayerTradePointBoundComponent component)) { job.endpoints.remove(endpoint.pos); job.live.remove(endpoint.pos); continue; }
                if (id.equals(component.tradePointId()) && core.hasComponentAddress(endpoint.type, endpoint.pos)) continue;
                if (component.tradePointId() != null) component.clearBindingFromCore(component.tradePointId());
                if (!component.bindTo(core)) { job.endpoints.remove(endpoint.pos); job.live.remove(endpoint.pos); }
            }
            var members = new HashMap<BlockPos, Set<BlockPos>>();
            var attachments = new HashMap<BlockPos, Set<BlockPos>>();
            var previousProof = topology.get(id);
            for (var endpoint : job.endpoints.values()) {
                var footprint = new HashSet<BlockPos>(endpoint.ports); footprint.add(endpoint.pos);
                if (PlayerTradeLogisticsEndpoints.loaded(level, endpoint.pos))
                    footprint.addAll(PlayerTradeLogisticsEndpoints.members(endpoint.pos, level.getBlockState(endpoint.pos)));
                else if (previousProof != null) footprint.addAll(previousProof.endpointMembers.getOrDefault(endpoint.pos, Set.of()));
                members.put(endpoint.pos, Set.copyOf(footprint));
                if (job.live.contains(endpoint.pos)) attachments.put(endpoint.pos, Set.copyOf(job.attachments.getOrDefault(endpoint.pos, Set.of())));
            }
            var coreMembers = PlayerTradeLogisticsEndpoints.coreMembers(core.getBlockPos(), core.getBlockState());
            if (job.local) {
                // Drop obsolete watch positions rather than accumulating every past local edit.
                for (var pos : job.nodes.keySet()) { observed.addAll(PlayerTradeTunnelConnections.affected(pos)); observed.add(pos.above()); }
                members.values().forEach(footprint -> footprint.forEach(pos -> observed.addAll(PlayerTradeTunnelConnections.affected(pos))));
                coreMembers.forEach(pos -> observed.addAll(PlayerTradeTunnelConnections.affected(pos)));
            }
            topology.put(id, new PlayerTradeLogisticsTopology(job.nodes, job.layouts, job.liveDistances.keySet(), attachments, members, coreMembers));
            dirty.remove(id); jobs.remove(id); localPlans.remove(id); faults.remove(id); pendingActivations.remove(id);
            edits.remove(id); fullOnly.remove(id); completions++;
            if (job.local) localCompletions++;
            for (var pos : old.nodes.keySet()) if (!job.nodes.containsKey(pos)) activeUpdates.put(pos, false);
            for (var pos : job.nodes.keySet()) activeUpdates.put(pos, job.liveDistances.containsKey(pos));
            replaceIndex(id, next, core);
            for (var other : job.superseded) if (pendingActivations.contains(other)) {
                var otherCore = PlayerTradePointSavedData.get(level).resolve(level, other);
                if (otherCore != null) rejectActivation(level, otherCore, "network_occupied");
            }
            setDirty(); core.logisticsChanged();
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
            // ACTIVE is visual only. In particular, do not feed deferred work-state
            // writes back into neighbor geometry updates and restart a valid draft.
            level.setBlock(pos, state.setValue(PlayerTradeLogisticsTunnelBlock.ACTIVE, active),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
    /** Replace only this network's contributions; retain shared watch entries belonging to other networks. */
    private void replaceIndex(UUID id, Network network, PlayerTradePointBlockEntity core) {
        Index old = indexes.remove(id);
        if (old == null) old = new Index(Set.of(), Set.of(), Set.of());
        var owned = new HashSet<BlockPos>();
        var watched = new HashSet<BlockPos>();
        if (network != null) {
            owned.addAll(network.nodes.keySet()); owned.addAll(network.coveredCores);
            network.endpoints.values().forEach(endpoint -> { owned.add(endpoint.pos); owned.addAll(endpoint.ports); });
            watched.addAll(network.observed);
            // Saved snapshots have no transient traversal frontier. Reconstruct enough
            // watch positions before their first post-load validation; never load chunks.
            for (var pos : owned) {
                watched.addAll(PlayerTradeTunnelConnections.affected(pos));
                watched.add(pos.above());
            }
            watched.add(network.core);
            if (core != null) for (var member : PlayerTradeLogisticsEndpoints.coreMembers(network.core, core.getBlockState()))
                watched.addAll(PlayerTradeTunnelConnections.affected(member));
            else for (var pos : BlockPos.betweenClosed(network.core.offset(-3, 0, -3), network.core.offset(3, 4, 3)))
                watched.add(pos.immutable());
        }
        var chunks = new HashSet<Long>();
        watched.forEach(pos -> chunks.add(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4)));
        var changedClaims = new HashSet<BlockPos>();
        for (var pos : old.claims) if (!owned.contains(pos)) {
            if (claims.remove(pos, id)) { indexEntries++; changedClaims.add(pos); }
        }
        for (var pos : owned) if (!old.claims.contains(pos) && claims.putIfAbsent(pos, id) == null) {
            indexEntries++; changedClaims.add(pos);
        }
        for (var pos : old.interests) if (!watched.contains(pos)) removeWatch(interests, pos, id);
        for (var pos : watched) if (!old.interests.contains(pos)) interests.computeIfAbsent(pos, ignored -> new LinkedHashSet<>()).add(id);
        for (var chunk : old.chunks) if (!chunks.contains(chunk)) removeWatch(watchers, chunk, id);
        for (var chunk : chunks) if (!old.chunks.contains(chunk)) watchers.computeIfAbsent(chunk, ignored -> new LinkedHashSet<>()).add(id);
        if (network != null) indexes.put(id, new Index(owned, watched, chunks));
        indexUpdates++;
        // Released territory may unblock a neighboring core. A draft that previously
        // stopped at this claim is also revalidated before publishing.
        var affected = new HashSet<UUID>();
        for (var pos : changedClaims) affected.addAll(interests.getOrDefault(pos, Set.of()));
        affected.remove(id);
        for (var other : affected) invalidate(other);
    }
    private static <K> void removeWatch(Map<K, Set<UUID>> map, K key, UUID id) {
        var entries = map.get(key);
        if (entries != null && entries.remove(id) && entries.isEmpty()) map.remove(key);
    }
    private void reindex() {
        // Full indexing is needed only once when loading SavedData.
        indexedRange = CargoVerseConfig.playerTradeLogisticsRange.get();
        networks.forEach((id, network) -> replaceIndex(id, network, null));
    }
    public Diagnostics diagnostics(ServerLevel level) {
        var budget = PlayerTradeLogisticsBudget.get(level.getServer());
        return new Diagnostics(networks.size(), dirty.size(), jobs.size() + localPlans.size(), activeUpdates.size(),
            changes, mergedChanges, ignoredChanges, starts, completions, discarded, failures,
            visits, rebuildNanos, maxSliceNanos, indexUpdates, indexEntries, budget.used(), budget.limit(), budget.peakUsed(),
            budget.tickNanos(), budget.peakNanos(), budget.lastUsed(), budget.lastNanos(),
            localAttempts, localCompletions, localFallbacks, localVisits, fullSearches);
    }
    /** Runtime-only counters: no packets, logs per block or SavedData writes. */
    public record Diagnostics(int networks, int paused, int rebuilding, int pendingVisuals,
        long changeEvents, long mergedEvents, long ignoredEvents, long rebuildsStarted,
        long rebuildsCompleted, long staleDrafts, long failedRebuilds, long visitedCandidates,
        long workNanos, long maxSliceNanos, long networkIndexUpdates, long changedClaimEntries,
        int serverTickWork, int serverTickBudget, int peakTickWork, long serverTickNanos, long serverPeakNanos,
        int previousTickWork, long previousTickNanos,
        long localAttempts, long localCompletions, long localFallbacks, long localVisitedCandidates, long fullSearches) {}
    private record Index(Set<BlockPos> claims, Set<BlockPos> interests, Set<Long> chunks) {}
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
            data.networks.putIfAbsent(id, new Network(BlockPos.of(row.getLong("Core")), nodes, endpoints, covered, layouts, Set.of()));
            data.dirty.add(id);
            data.queue.add(id);
            data.versions.put(id, 1L);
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
                           Map<BlockPos, PlayerTradeTunnelShape> layouts, Set<BlockPos> observed) {}
}
