package cn.or15.cargoverse.physics;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.CargoContainerSavedData;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoPhysicalState;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

final class SableCargoPhysicsAdapter implements CargoPhysicsAdapter {
    static final SableCargoPhysicsAdapter INSTANCE = new SableCargoPhysicsAdapter();
    private static final String PROVIDER = "sable";
    private static final String CARGO_ID_TAG = "VsTradeCargoBoxId";
    private final java.util.Set<ServerSubLevel> pendingMassPublications=java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private SableCargoPhysicsAdapter() {
    }

    @Override
    public AssemblyResult assembleContainer(ServerLevel level,
                                           long cargoBoxId,
                                           CargoPhysicalState entry,
                                           List<BlockPos> blockPositions) {
        if (level == null || entry == null || blockPositions == null || blockPositions.isEmpty()) {
            return AssemblyResult.skipped("Cargo box has no blocks to assemble");
        }

        try {
            Bounds bounds = Bounds.from(blockPositions);
            BoundingBox3i boundingBox = new BoundingBox3i(
                bounds.minX, bounds.minY, bounds.minZ,
                bounds.maxX, bounds.maxY, bounds.maxZ
            );
            ServerSubLevel subLevel = SubLevelAssemblyHelper.assembleBlocks(
                level,
                entry.origin(),
                blockPositions,
                boundingBox
            );
            if (subLevel == null) {
                return AssemblyResult.skipped("Sable returned no sublevel");
            }

            subLevel.setName("Cargo Container #" + cargoBoxId);
            UUID uniqueId = ensureUniqueId(subLevel);
            writeUserData(subLevel, cargoBoxId);
            int runtimeId = subLevel.getRuntimeId();
            return AssemblyResult.success(PROVIDER, uniqueId.toString(), runtimeId);
        } catch (RuntimeException throwable) {
            CargoVerseMod.LOGGER.warn("Unable to assemble cargo box {} with Sable", cargoBoxId, throwable);
            return AssemblyResult.skipped(throwable.getClass().getSimpleName() + ": " + throwable.getMessage());
        }
    }

    @Override
    public boolean removeContainer(ServerLevel level, long cargoBoxId, CargoPhysicalState entry) {
        ServerSubLevel subLevel = findSubLevel(level, entry).orElse(null);
        if (subLevel == null) {
            requestHoldingSubLevelLoad(level, entry);
            return false;
        }

        try {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            container.removeSubLevel(subLevel, SubLevelRemovalReason.REMOVED);
            return true;
        } catch (RuntimeException throwable) {
            CargoVerseMod.LOGGER.warn("Unable to remove Sable cargo box {}", entry.physicsId(), throwable);
            return false;
        }
    }

    private static void requestHoldingSubLevelLoad(ServerLevel level, CargoPhysicalState entry) {
        if (level == null || entry == null) return;
        try {
            UUID uniqueId = UUID.fromString(entry.physicsId());
            HoldingSubLevel holding = SubLevelContainer.getContainer(level).getHoldingChunkMap().getHoldingSubLevel(uniqueId);
            if (holding != null && holding.pointer() != null) {
                ChunkPos chunk = holding.pointer().chunkPos();
                level.getChunk(chunk.x, chunk.z);
            }
        } catch (IllegalArgumentException ignored) {
            // Invalid or absent Sable UUID; there is no physical structure that can be resolved.
        }
    }

    @Override
    public Map.Entry<Long, CargoPhysicalState> findContainerAt(ServerLevel level, CargoContainerSavedData metadata, BlockPos pos) {
        if (metadata == null || pos == null) {
            return null;
        }

        if (level != null) {
            Map.Entry<Long, CargoPhysicalState> plotMatch = findCargoBoxBySablePlot(level, metadata, pos);
            if (plotMatch != null) {
                return plotMatch;
            }

        }

        Map.Entry<Long, CargoPhysicalState> staticMatch = CargoPhysicsAdapter.super.findContainerAt(level, metadata, pos);
        if (staticMatch == null) {
            return null;
        }
        return PROVIDER.equals(staticMatch.getValue().physicsProvider()) ? null : staticMatch;
    }

    @Override
    public Vec3 containerCenter(ServerLevel level, CargoPhysicalState entry) {
        if (entry.physicsProvider().isBlank()) return CargoPhysicsAdapter.super.containerCenter(level, entry);
        var subLevel = findSubLevel(level, entry).orElse(null);
        if (subLevel == null) return null;
        var position = subLevel.logicalPose().position();
        return new Vec3(position.x(), position.y(), position.z());
    }

    @Override
    public List<Long> containersIntersecting(ServerLevel level, AABB bounds) {
        var region = new BoundingBox3d(bounds.minX, bounds.minY, bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ);
        var ids = new ArrayList<Long>();
        for (var subLevel : SubLevelContainer.getContainer(level).queryIntersecting(region)) {
            if (!(subLevel instanceof ServerSubLevel serverSubLevel) || serverSubLevel.isRemoved()) continue;
            var data = serverSubLevel.getUserDataTag();
            if (data != null && data.contains(CARGO_ID_TAG)) ids.add(data.getLong(CARGO_ID_TAG));
        }
        return ids;
    }

    @Override
    public Optional<CargoPhysicsState> getState(ServerLevel level, CargoPhysicalState entry) {
        ServerSubLevel subLevel = findSubLevel(level, entry).orElse(null);
        if (subLevel == null) {
            return Optional.empty();
        }

        try {
            var pose = subLevel.logicalPose();
            var position = pose.position();
            var orientation = pose.orientation();
            var linearVelocity = subLevel.latestLinearVelocity;
            var angularVelocity = subLevel.latestAngularVelocity;
            RigidBodyHandle handle = RigidBodyHandle.of(subLevel);
            if (handle != null && handle.isValid()) {
                linearVelocity = handle.getLinearVelocity(new org.joml.Vector3d());
                angularVelocity = handle.getAngularVelocity(new org.joml.Vector3d());
            }

            return Optional.of(new CargoPhysicsState(
                position.x(), position.y(), position.z(),
                linearVelocity.x(), linearVelocity.y(), linearVelocity.z(),
                angularVelocity.x(), angularVelocity.y(), angularVelocity.z(),
                orientation.x(), orientation.y(), orientation.z(), orientation.w()
            ));
        } catch (RuntimeException throwable) {
            CargoVerseMod.LOGGER.debug("Unable to read Sable cargo box state {}", entry.physicsId(), throwable);
            return Optional.empty();
        }
    }

    @Override
    public Optional<PhysicalBlockAccess> blockAccess(ServerLevel level, CargoPhysicalState entry) {
        if (entry == null || !PROVIDER.equals(entry.physicsProvider())) {
            return CargoPhysicsAdapter.super.blockAccess(level, entry);
        }
        ServerSubLevel subLevel = findSubLevel(level, entry).orElse(null);
        if (subLevel == null) {
            requestHoldingSubLevelLoad(level, entry);
            return Optional.empty();
        }
        try {
            return Optional.of(new PhysicalBlockAccess(
                subLevel.getPlot().getEmbeddedLevelAccessor(),
                BlockPos.ZERO));
        } catch (RuntimeException throwable) {
            CargoVerseMod.LOGGER.debug("Unable to open Sable cargo box blocks {}",
                entry.physicsId(), throwable);
            return Optional.empty();
        }
    }

    @Override
    public Optional<CargoMassPlaceholderHelper.MassAssignment> assignMass(
        ServerLevel level, CargoPhysicalState entry, double containerMass,
        double cargoMass) {
        ServerSubLevel subLevel = findSubLevel(level, entry).orElse(null);
        if (entry != null && PROVIDER.equals(entry.physicsProvider()) && subLevel == null) {
            requestHoldingSubLevelLoad(level, entry);
            return Optional.empty();
        }
        Optional<CargoMassPlaceholderHelper.MassAssignment> assignment =
            CargoPhysicsAdapter.super.assignMass(level, entry, containerMass,
                cargoMass);
        if (assignment.isEmpty() || subLevel == null) return assignment;
        if(!assignment.get().changed() && !pendingMassPublications.contains(subLevel)) return assignment;
        pendingMassPublications.add(subLevel);
        try {
            // AssignedMass lives in a block entity, so changing it does not emit
            // a vanilla block-state event. Rebuild and publish Sable's mass data
            // explicitly, then wake the body so the new inertia takes effect.
            var physicsSystem = SubLevelContainer.getContainer(level).physicsSystem();
            subLevel.buildMassTracker();
            subLevel.updateMergedMassData((float) physicsSystem.getPartialPhysicsTick());
            physicsSystem.getPipeline().onStatsChanged(subLevel);
            physicsSystem.getPipeline().wakeUp(subLevel);
            pendingMassPublications.remove(subLevel);
            return assignment;
        } catch (RuntimeException exception) {
            CargoVerseMod.LOGGER.warn("Unable to publish refreshed mass for cargo box {}",
                entry.physicsId(), exception);
            return Optional.empty();
        }
    }

    @Override
    public boolean hasPhysicsStructureInArea(ServerLevel level, BlockPos origin, Vec3i size) {
        if (level == null || origin == null || size == null || size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0) {
            return false;
        }

        try {
            double epsilon = 0.0001D;
            BoundingBox3d queryBounds = new BoundingBox3d(
                origin.getX() + epsilon,
                origin.getY() + epsilon,
                origin.getZ() + epsilon,
                origin.getX() + size.getX() - epsilon,
                origin.getY() + size.getY() - epsilon,
                origin.getZ() + size.getZ() - epsilon
            );
            for (SubLevel subLevel : SubLevelContainer.getContainer(level).queryIntersecting(queryBounds)) {
                if (subLevel != null && !subLevel.isRemoved()) {
                    return true;
                }
            }
        } catch (RuntimeException throwable) {
            CargoVerseMod.LOGGER.warn("Unable to check Sable physics occupancy before cargo spawn at {}", origin, throwable);
        }
        return false;
    }

    @Override
    public boolean isContainerLoaded(ServerLevel level, CargoPhysicalState entry) {
        if (level == null || entry == null) return false;
        if (!entry.physicsProvider().isBlank()) return findSubLevel(level, entry).isPresent();
        BlockPos origin = entry.origin();
        for (int x = origin.getX() >> 4; x <= (origin.getX() + Math.max(1, entry.sizeX()) - 1) >> 4; x++) {
            for (int z = origin.getZ() >> 4; z <= (origin.getZ() + Math.max(1, entry.sizeZ()) - 1) >> 4; z++) {
                if (!level.hasChunk(x, z)) return false;
            }
        }
        return true;
    }

    private Optional<ServerSubLevel> findSubLevel(ServerLevel level, CargoPhysicalState entry) {
        if (level == null || entry == null || entry.physicsId().isBlank()) {
            return Optional.empty();
        }
        try {
            UUID uniqueId = UUID.fromString(entry.physicsId());
            SubLevel subLevel = SubLevelContainer.getContainer(level).getSubLevel(uniqueId);
            if (!(subLevel instanceof ServerSubLevel serverSubLevel) || serverSubLevel.isRemoved()) {
                return Optional.empty();
            }
            return Optional.of(serverSubLevel);
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    private static Map.Entry<Long, CargoPhysicalState> findCargoBoxBySablePlot(ServerLevel level, CargoContainerSavedData metadata, BlockPos pos) {
        try {
            var plot = SubLevelContainer.getContainer(level).getPlot(new ChunkPos(pos));
            if (plot == null) {
                return null;
            }
            SubLevel subLevel = plot.getSubLevel();
            if (!(subLevel instanceof ServerSubLevel serverSubLevel) || serverSubLevel.isRemoved()) {
                return null;
            }
            CompoundTag userData = serverSubLevel.getUserDataTag();
            if (userData == null || !userData.contains(CARGO_ID_TAG)) {
                return null;
            }
            long cargoBoxId = userData.getLong(CARGO_ID_TAG);
            CargoContainerInstance asset = metadata.get(cargoBoxId);
            CargoPhysicalState entry = asset == null ? null : asset.physical();
            return entry == null ? null : Map.entry(cargoBoxId, entry);
        } catch (RuntimeException exception) {
            CargoVerseMod.LOGGER.debug("Unable to resolve Sable plot at {}", pos, exception);
            return null;
        }
    }


    private static UUID ensureUniqueId(ServerSubLevel subLevel) {
        UUID uniqueId = subLevel.getUniqueId();
        if (uniqueId != null) {
            return uniqueId;
        }
        uniqueId = UUID.randomUUID();
        subLevel.setUniqueId(uniqueId);
        return uniqueId;
    }

    private static void writeUserData(ServerSubLevel subLevel, long cargoBoxId) {
        CompoundTag tag = subLevel.getUserDataTag();
        if (tag == null) {
            tag = new CompoundTag();
        } else {
            tag = tag.copy();
        }
        tag.putLong(CARGO_ID_TAG, cargoBoxId);
        subLevel.setUserDataTag(tag);
    }

    private record Bounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        static Bounds from(List<BlockPos> positions) {
            int minX = Integer.MAX_VALUE;
            int minY = Integer.MAX_VALUE;
            int minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int maxY = Integer.MIN_VALUE;
            int maxZ = Integer.MIN_VALUE;
            for (BlockPos pos : positions) {
                minX = Math.min(minX, pos.getX());
                minY = Math.min(minY, pos.getY());
                minZ = Math.min(minZ, pos.getZ());
                maxX = Math.max(maxX, pos.getX());
                maxY = Math.max(maxY, pos.getY());
                maxZ = Math.max(maxZ, pos.getZ());
            }
            return new Bounds(minX, minY, minZ, maxX, maxY, maxZ);
        }
    }
}
