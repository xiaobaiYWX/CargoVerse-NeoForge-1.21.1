package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/** The only persisted authority for container assets, cargo loads, and physical assemblies. */
public final class CargoContainerSavedData extends SavedData {
    static final String DATA_NAME = "cargoverse_container_runtime_v2";
    static final int DATA_VERSION = 5;

    private final TreeMap<Long, CargoContainerInstance> entries = new TreeMap<>();
    private final Map<UUID, Set<Long>> byOwner = new LinkedHashMap<>();
    private final LinkedHashMap<Long, CargoPhysicalRemoval> pendingRemovals = new LinkedHashMap<>();
    private final LinkedHashSet<Long> pendingPhysicalRefreshes = new LinkedHashSet<>();
    private final Map<Long, CargoAssetActivity> activity = new LinkedHashMap<>();
    private final Map<UUID,Long> livingOwners=new LinkedHashMap<>();
    private final Map<UUID,CompoundTag> livingReleases=new LinkedHashMap<>();
    public Long livingOwner(UUID uuid) { return livingOwners.get(uuid); }
    private int livingReleaseCursor;
    public Map<UUID,CompoundTag> livingReleases(int budget) {
        var copy=new LinkedHashMap<UUID,CompoundTag>();if(livingReleases.isEmpty()) return copy;
        var ids=List.copyOf(livingReleases.keySet());int start=Math.floorMod(livingReleaseCursor,ids.size());
        int count=Math.min(budget,ids.size());
        for(int i=0;i<count;i++) {var id=ids.get((start+i)%ids.size());copy.put(id,livingReleases.get(id).copy());}
        livingReleaseCursor=(start+count)%ids.size();return copy;
    }
    public void beginLivingRelease(UUID token,CompoundTag intent) {
        if(livingReleases.size()>=4096) throw new IllegalStateException("Too many pending living releases");
        livingReleases.put(token,intent.copy());setDirty();
    }
    public void completeLivingRelease(UUID token) { livingReleases.remove(token);setDirty(); }
    /** Synchronous, atomic persistence barrier before crossing the entity-region/asset boundary. */
    public void persistLivingTransfer(ServerLevel level) {
        try {
            var directory=level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data");
            java.nio.file.Files.createDirectories(directory);
            var target=directory.resolve(DATA_NAME+".dat");var temporary=java.nio.file.Files.createTempFile(directory,DATA_NAME,".tmp");
            try {
                var envelope=new CompoundTag();envelope.put("data",save(new CompoundTag(),level.registryAccess()));
                net.minecraft.nbt.NbtUtils.addCurrentDataVersion(envelope);
                net.minecraft.nbt.NbtIo.writeCompressed(envelope,temporary);
                java.nio.file.Files.move(temporary,target,java.nio.file.StandardCopyOption.REPLACE_EXISTING,java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } finally { java.nio.file.Files.deleteIfExists(temporary); }
        } catch(java.io.IOException error) { throw new java.io.UncheckedIOException("Could not persist living transfer",error); }
    }
    private void refreshLivingOwners(CargoContainerInstance old,CargoContainerInstance value) {
        if(old!=null && old.load().content() instanceof cn.or15.cargoverse.cargo.entity.LivingCargoLoad living)
            living.entities().forEach(entity->livingOwners.remove(entity.uuid(),old.containerId()));
        if(value!=null && value.load().content() instanceof cn.or15.cargoverse.cargo.entity.LivingCargoLoad living)
            living.entities().forEach(entity->livingOwners.put(entity.uuid(),value.containerId()));
    }
    private static final int MAX_BUILDER_JOBS = 4096;
    private final Map<Long, CompoundTag> builderJobs = new LinkedHashMap<>();

    /** Server-thread task state; progress mutations must mark this ledger dirty. */
    public CompoundTag builderJob(long id) { return builderJobs.get(id); }

    public java.util.Collection<CompoundTag> builderJobs() {
        return List.copyOf(builderJobs.values());
    }

    public void putBuilderJob(long id, CompoundTag job) {
        if (!builderJobs.containsKey(id) && builderJobs.size() >= MAX_BUILDER_JOBS)
            throw new IllegalStateException("Too many builder jobs");
        builderJobs.put(id, job);
        setDirty();
    }

    public CompoundTag removeBuilderJob(long id) {
        var job = builderJobs.remove(id);
        setDirty();
        return job;
    }
    private long maintenanceCursor;
    private long nextContainerId = 1L;
    private long transportScheduleVersion;

    public CargoContainerSavedData() {}

    public static CargoContainerSavedData get(ServerLevel level) {
        MinecraftServer server = level.getServer();
        return server.overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(CargoContainerSavedData::new, CargoContainerSavedData::load), DATA_NAME);
    }

    public static CargoContainerSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        CargoContainerSavedData data = new CargoContainerSavedData();
        if (tag == null || tag.getInt("DataVersion") != DATA_VERSION) return data;
        data.nextContainerId = Math.max(1L, tag.getLong("NextContainerId"));
        var jobs = tag.getList("BuilderJobs", Tag.TAG_COMPOUND);
        if (jobs.size() > MAX_BUILDER_JOBS) throw new IllegalArgumentException("Too many builder jobs");
        for (int i = 0; i < jobs.size(); i++) {
            var job = jobs.getCompound(i);
            data.builderJobs.put(job.getLong("Id"), job.copy());
        }
        var releases=tag.getList("LivingReleases",Tag.TAG_COMPOUND);
        if(releases.size()>4096) throw new IllegalArgumentException("Too many living recovery records");
        for(int i=0;i<releases.size();i++) {
            var row=releases.getCompound(i);
            if(!row.hasUUID("Token")) throw new IllegalArgumentException("Living release token missing");
            data.livingReleases.put(row.getUUID("Token"),row.copy());
        }
        ListTag containers = tag.getList("Containers", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(containers.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            CargoContainerInstance value = CargoContainerInstanceCodec.decode(containers.getCompound(i), registries);
            if (value != null && value.containerId() > 0L) data.putInternal(value);
            if (value != null && data.entries.containsKey(value.containerId())) {
                data.activity.put(value.containerId(), CargoAssetActivity.decode(
                    containers.getCompound(i).getCompound("AssetActivity")));
            }
        }
        ListTag pending = tag.getList("PendingPhysicalRemovals", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(pending.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            CompoundTag row = pending.getCompound(i);
            long id = row.getLong("ContainerId");
            if (id > 0L && data.entries.containsKey(id)) {
                data.pendingRemovals.put(id, new CargoPhysicalRemoval(id, row.getString("DimensionId")));
            }
        }
        ListTag refreshes = tag.getList("PendingPhysicalRefreshes", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(refreshes.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            long id = refreshes.getCompound(i).getLong("ContainerId");
            if (id > 0L && data.entries.containsKey(id)) data.pendingPhysicalRefreshes.add(id);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", DATA_VERSION);
        var releases=new ListTag();livingReleases.values().forEach(row->releases.add(row.copy()));tag.put("LivingReleases",releases);
        var jobs = new ListTag();
        builderJobs.values().forEach(job -> jobs.add(job.copy()));
        tag.put("BuilderJobs", jobs);
        tag.putLong("NextContainerId", nextContainerId);
        ListTag containers = new ListTag();
        for (CargoContainerInstance value : entries.values()) {
            if (containers.size() >= SavedDataLimits.MAX_ENTRIES) break;
            CompoundTag row = CargoContainerInstanceCodec.encode(value);
            CargoAssetActivity observed = activity.get(value.containerId());
            if (observed != null) row.put("AssetActivity", observed.encode());
            containers.add(row);
        }
        tag.put("Containers", containers);
        ListTag pending = new ListTag();
        for (CargoPhysicalRemoval value : pendingRemovals.values()) {
            if (pending.size() >= SavedDataLimits.MAX_ENTRIES) break;
            CompoundTag row = new CompoundTag();
            row.putLong("ContainerId", value.containerId());
            row.putString("DimensionId", value.dimensionId());
            pending.add(row);
        }
        tag.put("PendingPhysicalRemovals", pending);
        ListTag refreshes = new ListTag();
        for (long id : pendingPhysicalRefreshes) {
            if (refreshes.size() >= SavedDataLimits.MAX_ENTRIES) break;
            CompoundTag row = new CompoundTag();
            row.putLong("ContainerId", id);
            refreshes.add(row);
        }
        tag.put("PendingPhysicalRefreshes", refreshes);
        return tag;
    }

    public long allocateId() { long id = nextContainerId++; setDirty(); return id; }
    public CargoContainerInstance get(long id) { return entries.get(id); }
    public List<CargoContainerInstance> all() { return List.copyOf(entries.values()); }

    public List<CargoContainerInstance> ownedBy(UUID ownerId) {
        Set<Long> ids = byOwner.get(ownerId);
        if (ids == null) return List.of();
        List<CargoContainerInstance> values = new ArrayList<>(ids.size());
        for (long id : ids) {
            CargoContainerInstance value = entries.get(id);
            if (value != null && Objects.equals(ownerId, value.ownerId())) values.add(value);
        }
        return List.copyOf(values);
    }

    public void put(CargoContainerInstance value) {
        if (value == null || value.containerId() <= 0L) return;
        CargoContainerInstance previous = entries.get(value.containerId());
        if (previous == null && entries.size() >= SavedDataLimits.MAX_ENTRIES) return;
        boolean scheduleChanged = scheduled(previous) != scheduled(value)
            || previous != null && scheduled(value)
            && (!previous.load().goodId().equals(value.load().goodId())
            || !previous.load().content().session().rules().equals(value.load().content().session().rules()));
        putInternal(value);
        if (scheduleChanged) transportScheduleVersion++;
        setDirty();
    }

    public void remove(long id) {
        CargoContainerInstance previous = entries.remove(id);
        refreshLivingOwners(previous,null);
        if (previous == null) return;
        removeOwner(previous.ownerId(), id);
        pendingRemovals.remove(id);
        pendingPhysicalRefreshes.remove(id);
        activity.remove(id);
        if (scheduled(previous)) transportScheduleVersion++;
        setDirty();
    }

    public List<CargoContainerInstance> scheduledTransports() {
        return entries.values().stream().filter(CargoContainerSavedData::scheduled).toList();
    }
    public List<CargoContainerInstance> invalid() {
        return entries.values().stream().filter(value -> value.hasCargo() && value.load().isInvalid()).toList();
    }
    /** Every inspected asset consumes budget, including active and pending assets. */
    public List<CargoContainerInstance> pollMaintenance(int budget) {
        if (budget <= 0 || entries.isEmpty()) return List.of();
        List<CargoContainerInstance> out = new ArrayList<>();
        for (CargoContainerInstance value : entries.tailMap(maintenanceCursor, false).values()) {
            out.add(value);
            if (out.size() >= budget) break;
        }
        maintenanceCursor = out.size() < budget ? 0 : out.getLast().containerId();
        return List.copyOf(out);
    }

    public CargoAssetActivity observeActivity(long id, long now, boolean unloaded, boolean ownerOnline) {
        CargoAssetActivity previous = activity.getOrDefault(id, new CargoAssetActivity(0, 0));
        CargoAssetActivity next = previous.observe(now, unloaded, ownerOnline);
        if (entries.containsKey(id) && !next.equals(previous)) {
            activity.put(id, next);
            setDirty();
        }
        return next;
    }

    public void recordOwnerOnline(UUID owner, long now) {
        for (long id : byOwner.getOrDefault(owner, Set.of())) {
            CargoAssetActivity previous = activity.getOrDefault(id, new CargoAssetActivity(0, 0));
            activity.put(id, new CargoAssetActivity(previous.unloadedSince(), now));
            setDirty();
        }
    }

    public boolean isRemovalPending(long id) {
        return pendingRemovals.containsKey(id);
    }
    public long transportScheduleVersion() { return transportScheduleVersion; }

    public List<Map.Entry<Long, CargoPhysicalState>> physicalEntriesAfter(long exclusiveId, int limit,
                                                                          String dimensionId) {
        if (limit <= 0) return List.of();
        List<Map.Entry<Long, CargoPhysicalState>> out = new ArrayList<>();
        for (Map.Entry<Long, CargoContainerInstance> row : entries.tailMap(exclusiveId, false).entrySet()) {
            CargoPhysicalState physical = row.getValue().physical();
            if (physical == null || !sameDimension(physical, dimensionId)) continue;
            out.add(Map.entry(row.getKey(), physical));
            if (out.size() >= limit) break;
        }
        return List.copyOf(out);
    }

    public Map.Entry<Long, CargoPhysicalState> physicalContaining(BlockPos pos, String dimensionId) {
        if (pos == null) return null;
        for (CargoContainerInstance value : entries.values()) {
            CargoPhysicalState physical = value.physical();
            if (physical == null || !sameDimension(physical, dimensionId)) continue;
            BlockPos origin = physical.origin();
            if (pos.getX() >= origin.getX() && pos.getX() < origin.getX() + physical.sizeX()
                && pos.getY() >= origin.getY() && pos.getY() < origin.getY() + physical.sizeY()
                && pos.getZ() >= origin.getZ() && pos.getZ() < origin.getZ() + physical.sizeZ()) {
                return Map.entry(value.containerId(), physical);
            }
        }
        return null;
    }

    public void queueRemoval(long id, String dimensionId) {
        if (entries.containsKey(id) && pendingRemovals.putIfAbsent(
            id, new CargoPhysicalRemoval(id, safe(dimensionId))) == null) setDirty();
    }

    public List<CargoPhysicalRemoval> pollPendingRemovals(int budget) {
        int count = Math.min(Math.max(0, budget), pendingRemovals.size());
        List<CargoPhysicalRemoval> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Map.Entry<Long, CargoPhysicalRemoval> first = pendingRemovals.entrySet().iterator().next();
            pendingRemovals.remove(first.getKey());
            pendingRemovals.put(first.getKey(), first.getValue());
            out.add(first.getValue());
        }
        return List.copyOf(out);
    }

    public void queuePhysicalRefresh(long id) {
        if (entries.containsKey(id) && pendingPhysicalRefreshes.add(id)) setDirty();
    }

    public void completePhysicalRefresh(long id) {
        if (pendingPhysicalRefreshes.remove(id)) setDirty();
    }

    public List<Long> pollPendingPhysicalRefreshes(int budget) {
        int count = Math.min(Math.max(0, budget), pendingPhysicalRefreshes.size());
        List<Long> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            long first = pendingPhysicalRefreshes.iterator().next();
            pendingPhysicalRefreshes.remove(first);
            pendingPhysicalRefreshes.add(first);
            out.add(first);
        }
        return List.copyOf(out);
    }

    private void putInternal(CargoContainerInstance value) {
        refreshLivingOwners(entries.get(value.containerId()),value);
        CargoContainerInstance previous = entries.put(value.containerId(), value);
        if (previous != null && !Objects.equals(previous.ownerId(), value.ownerId())) {
            activity.remove(value.containerId());
        } else if (previous != null && !Objects.equals(previous.physical(), value.physical())) {
            CargoAssetActivity observed = activity.get(value.containerId());
            if (observed != null) activity.put(value.containerId(), new CargoAssetActivity(0, observed.ownerLastOnline()));
        }
        if (previous == null || !Objects.equals(previous.ownerId(),value.ownerId())) {
            if (previous != null) removeOwner(previous.ownerId(),previous.containerId());
            byOwner.computeIfAbsent(value.ownerId(),ignored -> new LinkedHashSet<>()).add(value.containerId());
        }
        nextContainerId = Math.max(nextContainerId, value.containerId() + 1L);
    }

    private void removeOwner(UUID owner, long id) {
        Set<Long> ids = byOwner.get(owner);
        if (ids == null) return;
        ids.remove(id);
        if (ids.isEmpty()) byOwner.remove(owner);
    }

    private static boolean scheduled(CargoContainerInstance value) {
        return cn.or15.cargoverse.cargo.transport.CargoTransportService.needsUpdates(value);
    }


    private static boolean sameDimension(CargoPhysicalState physical, String dimensionId) {
        return physical.dimensionId().isBlank() || physical.dimensionId().equals(safe(dimensionId));
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }

    public record CargoPhysicalRemoval(long containerId, String dimensionId) {
        public CargoPhysicalRemoval { dimensionId = safe(dimensionId); }
    }
}
