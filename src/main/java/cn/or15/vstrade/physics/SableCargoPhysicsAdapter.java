package cn.or15.vstrade.physics;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.cargo.CargoBoxSavedData;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

final class SableCargoPhysicsAdapter implements CargoPhysicsAdapter {
    static final SableCargoPhysicsAdapter INSTANCE = new SableCargoPhysicsAdapter();
    private static final String PROVIDER = "sable";

    private SableCargoPhysicsAdapter() {
    }

    @Override
    public AssemblyResult assembleCargoBox(ServerLevel level,
                                           long cargoBoxId,
                                           CargoBoxSavedData.CargoBoxEntry entry,
                                           List<BlockPos> blockPositions,
                                           double targetMass) {
        if (level == null || entry == null || blockPositions == null || blockPositions.isEmpty()) {
            return AssemblyResult.skipped("Cargo box has no blocks to assemble");
        }

        try {
            ClassLoader loader = getClass().getClassLoader();
            Class<?> boundsClass = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3i", false, loader);
            Class<?> boundsInterface = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3ic", false, loader);
            Class<?> helperClass = Class.forName("dev.ryanhcode.sable.api.SubLevelAssemblyHelper", false, loader);

            Bounds bounds = Bounds.from(blockPositions);
            Constructor<?> boundsConstructor = boundsClass.getConstructor(int.class, int.class, int.class, int.class, int.class, int.class);
            Object boundingBox = boundsConstructor.newInstance(bounds.minX, bounds.minY, bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ);

            Method assembleBlocks = helperClass.getMethod("assembleBlocks", ServerLevel.class, BlockPos.class, Iterable.class, boundsInterface);
            Object subLevel = assembleBlocks.invoke(null, level, entry.origin() == null ? blockPositions.get(0) : entry.origin(), blockPositions, boundingBox);
            if (subLevel == null) {
                return AssemblyResult.skipped("Sable returned no sublevel");
            }

            setSubLevelName(subLevel, entry.customName());
            UUID uniqueId = ensureUniqueId(subLevel);
            writeUserData(subLevel, cargoBoxId, entry);
            SableCargoMassOverride.configure(subLevel, targetMass);
            int runtimeId = intValue(subLevel.getClass().getMethod("getRuntimeId").invoke(subLevel));
            return AssemblyResult.success(PROVIDER, uniqueId.toString(), runtimeId);
        } catch (Throwable throwable) {
            VsKubeBridgeMod.LOGGER.warn("Unable to assemble cargo box {} with Sable", cargoBoxId, throwable);
            return AssemblyResult.skipped(throwable.getClass().getSimpleName() + ": " + throwable.getMessage());
        }
    }

    @Override
    public boolean removeCargoBox(ServerLevel level, CargoBoxSavedData.CargoBoxEntry entry) {
        Object subLevel = findSubLevel(level, entry).orElse(null);
        if (subLevel == null) {
            return false;
        }

        try {
            ClassLoader loader = getClass().getClassLoader();
            Class<?> containerClass = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer", false, loader);
            Class<?> subLevelClass = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel", false, loader);
            Class<?> reasonClass = Class.forName("dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason", false, loader);
            Object container = containerClass.getMethod("getContainer", ServerLevel.class).invoke(null, level);
            Object removedReason = Enum.valueOf((Class<? extends Enum>) reasonClass.asSubclass(Enum.class), "REMOVED");
            containerClass.getMethod("removeSubLevel", subLevelClass, reasonClass).invoke(container, subLevel, removedReason);
            return true;
        } catch (Throwable throwable) {
            VsKubeBridgeMod.LOGGER.warn("Unable to remove Sable cargo box {}", entry.physicsId(), throwable);
            return false;
        }
    }

    @Override
    public Map.Entry<Long, CargoBoxSavedData.CargoBoxEntry> findCargoBoxAt(ServerLevel level, CargoBoxSavedData metadata, BlockPos pos) {
        if (metadata == null || pos == null) {
            return null;
        }

        if (level != null) {
            Map.Entry<Long, CargoBoxSavedData.CargoBoxEntry> plotMatch = findCargoBoxBySablePlot(level, metadata, pos);
            if (plotMatch != null) {
                return plotMatch;
            }

        }

        Map.Entry<Long, CargoBoxSavedData.CargoBoxEntry> staticMatch = CargoPhysicsAdapter.super.findCargoBoxAt(level, metadata, pos);
        if (staticMatch == null) {
            return null;
        }
        return PROVIDER.equals(staticMatch.getValue().physicsProvider()) ? null : staticMatch;
    }

    @Override
    public Optional<CargoPhysicsState> getState(ServerLevel level, CargoBoxSavedData.CargoBoxEntry entry) {
        Object subLevel = findSubLevel(level, entry).orElse(null);
        if (subLevel == null) {
            return Optional.empty();
        }

        try {
            Object pose = subLevel.getClass().getMethod("logicalPose").invoke(subLevel);
            Object position = pose.getClass().getMethod("position").invoke(pose);
            Object orientation = pose.getClass().getMethod("orientation").invoke(pose);
            double posX = doubleValue(position, "x");
            double posY = doubleValue(position, "y");
            double posZ = doubleValue(position, "z");

            Object linearVelocity = null;
            Object angularVelocity = null;
            try {
                Class<?> handleClass = Class.forName("dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle", false, getClass().getClassLoader());
                Object handle = handleClass.getMethod("of", subLevel.getClass()).invoke(null, subLevel);
                if (handle != null && Boolean.TRUE.equals(handleClass.getMethod("isValid").invoke(handle))) {
                    linearVelocity = handleClass.getMethod("getLinearVelocity").invoke(handle);
                    angularVelocity = handleClass.getMethod("getAngularVelocity").invoke(handle);
                }
            } catch (Throwable ignored) {
                linearVelocity = subLevel.getClass().getField("latestLinearVelocity").get(subLevel);
                angularVelocity = subLevel.getClass().getField("latestAngularVelocity").get(subLevel);
            }

            return Optional.of(new CargoPhysicsState(
                posX,
                posY,
                posZ,
                vectorComponent(linearVelocity, "x"),
                vectorComponent(linearVelocity, "y"),
                vectorComponent(linearVelocity, "z"),
                vectorComponent(angularVelocity, "x"),
                vectorComponent(angularVelocity, "y"),
                vectorComponent(angularVelocity, "z"),
                doubleValue(orientation, "x"),
                doubleValue(orientation, "y"),
                doubleValue(orientation, "z"),
                doubleValue(orientation, "w")
            ));
        } catch (Throwable throwable) {
            VsKubeBridgeMod.LOGGER.debug("Unable to read Sable cargo box state {}", entry.physicsId(), throwable);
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
        } catch (Throwable throwable) {
            VsKubeBridgeMod.LOGGER.warn("Unable to check Sable physics occupancy before cargo spawn at {}", origin, throwable);
        }
        return false;
    }

    private Optional<Object> findSubLevel(ServerLevel level, CargoBoxSavedData.CargoBoxEntry entry) {
        if (level == null || entry == null || entry.physicsId() == null || entry.physicsId().isBlank()) {
            return Optional.empty();
        }
        try {
            UUID uniqueId = UUID.fromString(entry.physicsId());
            ClassLoader loader = getClass().getClassLoader();
            Class<?> containerClass = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer", false, loader);
            Object container = containerClass.getMethod("getContainer", ServerLevel.class).invoke(null, level);
            Object subLevel = containerClass.getMethod("getSubLevel", UUID.class).invoke(container, uniqueId);
            if (subLevel == null || Boolean.TRUE.equals(subLevel.getClass().getMethod("isRemoved").invoke(subLevel))) {
                return Optional.empty();
            }
            return Optional.of(subLevel);
        } catch (Throwable ignored) {
            return Optional.empty();
        }
    }

    private static Map.Entry<Long, CargoBoxSavedData.CargoBoxEntry> findCargoBoxBySablePlot(ServerLevel level, CargoBoxSavedData metadata, BlockPos pos) {
        try {
            ClassLoader loader = SableCargoPhysicsAdapter.class.getClassLoader();
            Class<?> containerClass = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer", false, loader);
            Object container = containerClass.getMethod("getContainer", ServerLevel.class).invoke(null, level);
            Object plot = containerClass.getMethod("getPlot", ChunkPos.class).invoke(container, new ChunkPos(pos));
            if (plot == null) {
                return null;
            }
            Object subLevel = plot.getClass().getMethod("getSubLevel").invoke(plot);
            if (subLevel == null || Boolean.TRUE.equals(subLevel.getClass().getMethod("isRemoved").invoke(subLevel))) {
                return null;
            }
            CompoundTag userData = (CompoundTag) subLevel.getClass().getMethod("getUserDataTag").invoke(subLevel);
            if (userData == null || !userData.contains("VsTradeCargoBoxId")) {
                return null;
            }
            long cargoBoxId = userData.getLong("VsTradeCargoBoxId");
            CargoBoxSavedData.CargoBoxEntry entry = metadata.get(cargoBoxId);
            return entry == null ? null : Map.entry(cargoBoxId, entry);
        } catch (Throwable ignored) {
            return null;
        }
    }


    private static void setSubLevelName(Object subLevel, String name) throws ReflectiveOperationException {
        if (name == null || name.isBlank()) {
            return;
        }
        subLevel.getClass().getMethod("setName", String.class).invoke(subLevel, name);
    }

    private static UUID ensureUniqueId(Object subLevel) throws ReflectiveOperationException {
        Method getUniqueId = subLevel.getClass().getMethod("getUniqueId");
        UUID uniqueId = (UUID) getUniqueId.invoke(subLevel);
        if (uniqueId != null) {
            return uniqueId;
        }
        uniqueId = UUID.randomUUID();
        subLevel.getClass().getMethod("setUniqueId", UUID.class).invoke(subLevel, uniqueId);
        return uniqueId;
    }

    private static void writeUserData(Object subLevel, long cargoBoxId, CargoBoxSavedData.CargoBoxEntry entry) throws ReflectiveOperationException {
        CompoundTag tag = (CompoundTag) subLevel.getClass().getMethod("getUserDataTag").invoke(subLevel);
        if (tag == null) {
            tag = new CompoundTag();
        } else {
            tag = tag.copy();
        }
        tag.putLong("VsTradeCargoBoxId", cargoBoxId);
        tag.putString("VsTradeRuntimeId", safe(entry.runtimeId()));
        tag.putString("VsTradeOwnerId", safe(entry.ownerId()));
        tag.putString("VsTradeCargoDefinitionId", safe(entry.presetId()));
        tag.putString("VsTradePresetId", safe(entry.presetId()));
        tag.putString("VsTradeCargoType", safe(entry.cargoType()));
        subLevel.getClass().getMethod("setUserDataTag", CompoundTag.class).invoke(subLevel, tag);
    }

    private static int intValue(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }

    private static double vectorComponent(Object value, String component) {
        if (value == null) {
            return 0.0D;
        }
        return doubleValue(value, component);
    }

    private static double doubleValue(Object value, String component) {
        if (value == null) {
            return 0.0D;
        }
        try {
            return ((Number) value.getClass().getMethod(component).invoke(value)).doubleValue();
        } catch (ReflectiveOperationException ignored) {
            try {
                return ((Number) value.getClass().getField(component).get(value)).doubleValue();
            } catch (ReflectiveOperationException ignoredAgain) {
                return 0.0D;
            }
        }
    }

    private static String safe(String value) {
        return value == null ? "" : value;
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
