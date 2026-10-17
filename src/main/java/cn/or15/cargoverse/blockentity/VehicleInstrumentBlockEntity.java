package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.VehicleInstrumentBlock;
import cn.or15.cargoverse.mixin.sable.FloatingBlockControllerAccessor;
import cn.or15.cargoverse.mixin.sable.FloatingBlockDataAccessor;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentModules;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentType;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.WorldUiTargetCache;
import cn.or15.cargoverse.worldui.vehicle.VehicleInstrumentWorldUi;
import cn.or15.cargoverse.worldui.vehicle.VehicleLoadMeterWorldUi;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.ServerBalloon;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.map.BalloonMap;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.physics.floating_block.FloatingClusterContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Production housing host: samples only its containing body, never nearby vehicles or saved readings. */
public final class VehicleInstrumentBlockEntity extends BlockEntity implements WorldUiController {
    private static final Vec3 NO_VELOCITY = new Vec3(Double.NaN, Double.NaN, Double.NaN);
    private static final int SAMPLE_INTERVAL_TICKS = 4;
    private static final double SYNC_DELTA_SQUARED = 0.0001D;
    private final VehicleInstrumentModules modules;
    private Vec3 linearVelocity = NO_VELOCITY;
    private double totalMass = Double.NaN;
    private double maximumLift = Double.NaN;
    private double airPressurePercent = Double.NaN;

    public VehicleInstrumentBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.VEHICLE_INSTRUMENT.get(), pos, state);
        // Keep existing single-dial placements until they migrate to the modular base on load.
        var legacyType = ((VehicleInstrumentBlock) state.getBlock()).instrumentType();
        this.modules = new VehicleInstrumentModules(legacyType);
    }

    public boolean isLoadMeter() {
        return ((VehicleInstrumentBlock) getBlockState().getBlock()).instrumentType() == VehicleInstrumentType.LOAD;
    }

    public List<VehicleInstrumentType> modules() { return this.modules.entries(); }

    public boolean canAddModule() { return !isRemoved() && !isLoadMeter() && !this.modules.isFull(); }

    public boolean addModule(VehicleInstrumentType type) {
        if (this.level == null || this.level.isClientSide || !canAddModule() || !this.modules.add(type)) return false;
        setChanged();
        updateModuleCount();
        this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }

    private void updateModuleCount() {
        if (!isLoadMeter() && getBlockState().getValue(VehicleInstrumentBlock.INSTRUMENTS) != this.modules.size()) {
            this.level.setBlock(this.worldPosition, getBlockState().setValue(VehicleInstrumentBlock.INSTRUMENTS, this.modules.size()),
                Block.UPDATE_ALL);
        }
    }

    public void dropModules() {
        if (this.level == null || this.level.isClientSide) return;
        var installed = this.modules.drain();
        for (var type : installed) {
            Block.popResource(this.level, this.worldPosition, new ItemStack(BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, type.id()))));
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level == null || this.level.isClientSide || isLoadMeter()) return;
        if (getBlockState().is(ModBlocks.VEHICLE_INSTRUMENT_BASE.get())) {
            updateModuleCount();
            return;
        }
        migrateLegacyHousing();
    }

    private void migrateLegacyHousing() {
        var installed = this.modules.drain();
        var facing = getBlockState().getValue(VehicleInstrumentBlock.FACING);
        if (this.level.setBlock(this.worldPosition, ModBlocks.VEHICLE_INSTRUMENT_BASE.get().defaultBlockState()
                .setValue(VehicleInstrumentBlock.FACING, facing)
                .setValue(VehicleInstrumentBlock.INSTRUMENTS, installed.size()), Block.UPDATE_ALL)
                && this.level.getBlockEntity(this.worldPosition) instanceof VehicleInstrumentBlockEntity replacement) {
            replacement.modules.restore(installed);
            replacement.setChanged();
            this.level.sendBlockUpdated(this.worldPosition, replacement.getBlockState(), replacement.getBlockState(), Block.UPDATE_CLIENTS);
        } else {
            this.modules.restore(installed);
        }
    }

    public Vec3 linearVelocity() {
        return this.linearVelocity;
    }

    public double totalMass() { return this.totalMass; }
    public double maximumLift() { return this.maximumLift; }
    public double airPressurePercent() { return this.airPressurePercent; }

    public static void serverTick(Level level, BlockPos pos, BlockState state, VehicleInstrumentBlockEntity instrument) {
        if (level.getGameTime() % SAMPLE_INTERVAL_TICKS != 0) return;
        boolean changed = false;
        if (instrument.isLoadMeter()) {
            changed = instrument.sampleLoadMeter(level, pos);
        } else {
            if (instrument.modules.contains(VehicleInstrumentType.AIR_PRESSURE)) {
                changed = instrument.sampleAirPressure(level, pos);
            }
            if (instrument.modules.needsVelocity()) changed |= instrument.sampleVelocity(level, pos);
        }
        if (changed) level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }

    private boolean sampleVelocity(Level level, BlockPos pos) {
        Vec3 next = NO_VELOCITY;
        var containing = Sable.HELPER.getContaining(level, pos);
        if (containing instanceof ServerSubLevel vehicle && !vehicle.isRemoved()) {
            var handle = RigidBodyHandle.of(vehicle);
            var velocity = handle != null && handle.isValid()
                ? handle.getLinearVelocity(new Vector3d()) : vehicle.latestLinearVelocity;
            if (velocity != null && Double.isFinite(velocity.x()) && Double.isFinite(velocity.y())
                && Double.isFinite(velocity.z())) next = new Vec3(velocity.x(), velocity.y(), velocity.z());
        }
        Vec3 previous = this.linearVelocity;
        if (next.equals(previous)) return false;
        boolean sameAvailability = Double.isFinite(next.x) == Double.isFinite(previous.x);
        boolean sameMotionState = (next.horizontalDistanceSqr() == 0) == (previous.horizontalDistanceSqr() == 0);
        if (sameAvailability && sameMotionState && next.distanceToSqr(previous) < SYNC_DELTA_SQUARED) return false;
        this.linearVelocity = next;
        return true;
    }

    private boolean sampleLoadMeter(Level level, BlockPos pos) {
        double mass = Double.NaN, lift = Double.NaN;
        var containing = Sable.HELPER.getContaining(level, pos);
        if (containing instanceof ServerSubLevel vehicle && !vehicle.isRemoved()) {
            var tracker = vehicle.getMassTracker();
            if (tracker != null && !tracker.isInvalid() && Double.isFinite(tracker.getMass())) {
                mass = Math.rint(tracker.getMass());
            }
            double availableLift = maximumLift(vehicle);
            if (Double.isFinite(availableLift)) lift = Math.rint(availableLift);
        }
        if (Double.compare(this.totalMass, mass) == 0 && Double.compare(this.maximumLift, lift) == 0) return false;
        this.totalMass = mass;
        this.maximumLift = lift;
        return true;
    }

    private boolean sampleAirPressure(Level level, BlockPos pos) {
        Vector3d worldPosition = new Vector3d(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
        var containing = Sable.HELPER.getContaining(level, pos);
        if (containing instanceof ServerSubLevel vehicle) {
            if (vehicle.isRemoved()) {
                if (Double.isNaN(this.airPressurePercent)) return false;
                this.airPressurePercent = Double.NaN;
                return true;
            }
            vehicle.logicalPose().transformPosition(worldPosition);
        }
        // Sable supplies a relative coefficient, not pascals. Sample at physical world altitude.
        double pressure = DimensionPhysicsData.getAirPressure(level, worldPosition);
        double pressurePercent = Double.isFinite(pressure) && pressure >= 0 ? Math.rint(pressure * 100.0D) : Double.NaN;
        if (Double.compare(this.airPressurePercent, pressurePercent) == 0) return false;
        this.airPressurePercent = pressurePercent;
        return true;
    }

    /** Current-environment capacity before mass/inertia limiting; no wings or actual-force sampling. */
    private static double maximumLift(ServerSubLevel vehicle) {
        double gravity = DimensionPhysicsData.getGravity(vehicle.getLevel(), vehicle.logicalPose().position()).length();
        if (!Double.isFinite(gravity)) return Double.NaN;
        if (gravity == 0) return 0;
        var materials = ((FloatingBlockControllerAccessor) vehicle.getFloatingBlockController()).cargoverse$getFloatingMaterials();
        double lift = materialCapacity(materials) * gravity;
        for (var contraption : vehicle.getPlot().getContraptions()) {
            if (contraption.sable$isValid()) {
                lift += materialCapacity(contraption.sable$getFloatingClusterContainer()) * gravity;
            }
        }
        // Aeronautics already maintains a unique balloon set; heater count must not multiply lift.
        // Read balloon records directly so residual gas still counts after the last heater is removed.
        for (var candidate : BalloonMap.MAP.get(vehicle.getLevel()).getBalloons()) {
            if (!(candidate instanceof ServerBalloon balloon) || !balloon.isValid()
                    || balloon.getCapacity() <= 0 || balloon.getTotalFilledVolume() <= 0
                    || Sable.HELPER.getContaining(vehicle.getLevel(), balloon.getControllerPos()) != vehicle) continue;
            Vec3 center = balloon.getCenter();
            Vector3d worldCenter = vehicle.logicalPose().transformPosition(new Vector3d(center.x, center.y, center.z));
            double pressure = DimensionPhysicsData.getAirPressure(vehicle.getLevel(), worldCenter);
            double balloonGravity = DimensionPhysicsData.getGravity(vehicle.getLevel(), worldCenter).length();
            // getTotalLift is gas amount * gas lift strength, not the final force.
            lift += Math.max(0, balloon.getTotalLift()) * Math.max(0, pressure) * balloonGravity;
        }
        return lift;
    }

    private static double materialCapacity(FloatingClusterContainer container) {
        double capacity = 0;
        for (var cluster : container.clusters) {
            var material = cluster.getMaterial();
            if (material.liftStrength() <= 0) continue;
            var data = cluster.getBlockData();
            double amount = ((FloatingBlockDataAccessor) data).cargoverse$getMaterialAmount();
            double pressure = material.scaleWithPressure() ? data.getPressureScale() : 1.0D;
            capacity += material.liftStrength() * Math.max(0, amount) * Math.max(0, pressure);
        }
        return capacity;
    }

    @Override
    public boolean isWorldUiStructureValid() {
        return !isRemoved() && this.level != null && this.level.getBlockEntity(this.worldPosition) == this
            && getBlockState().getBlock() instanceof VehicleInstrumentBlock;
    }

    @Override
    public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        if (isLoadMeter()) {
            return WorldUiTargetCache.snapshot(this,
                VehicleLoadMeterWorldUi.DEFINITION_ID, 0L, 0,
                () -> VehicleLoadMeterWorldUi.anchors(this.worldPosition, getBlockState().getValue(VehicleInstrumentBlock.FACING)));
        }
        return WorldUiTargetCache.snapshot(this,
            VehicleInstrumentWorldUi.DEFINITION_ID, this.modules.size(), this.modules.size(),
            () -> VehicleInstrumentWorldUi.anchors(this.worldPosition, getBlockState().getValue(VehicleInstrumentBlock.FACING), this.modules.size()));
    }

    private void writeModules(CompoundTag tag) {
        if (isLoadMeter()) return;
        this.modules.write(tag);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeModules(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeModules(tag);
        if (this.modules.needsVelocity() && Double.isFinite(this.linearVelocity.x)) {
            tag.putDouble("VelocityX", this.linearVelocity.x);
            tag.putDouble("VelocityY", this.linearVelocity.y);
            tag.putDouble("VelocityZ", this.linearVelocity.z);
        }
        if (isLoadMeter()) {
            if (Double.isFinite(this.totalMass)) tag.putDouble("TotalMass", this.totalMass);
            if (Double.isFinite(this.maximumLift)) tag.putDouble("MaximumLift", this.maximumLift);
        }
        if (this.modules.contains(VehicleInstrumentType.AIR_PRESSURE) && Double.isFinite(this.airPressurePercent)) {
            tag.putDouble("AirPressurePercent", this.airPressurePercent);
        }
        return tag;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (!isLoadMeter()) this.modules.read(tag);
        this.totalMass = isLoadMeter() ? syncedNumber(tag, "TotalMass") : Double.NaN;
        this.maximumLift = isLoadMeter() ? syncedNumber(tag, "MaximumLift") : Double.NaN;
        this.airPressurePercent = this.modules.contains(VehicleInstrumentType.AIR_PRESSURE)
            ? syncedNumber(tag, "AirPressurePercent") : Double.NaN;
        this.linearVelocity = NO_VELOCITY;
        if (this.modules.needsVelocity() && tag.contains("VelocityX") && tag.contains("VelocityY") && tag.contains("VelocityZ")) {
            double x = tag.getDouble("VelocityX"), y = tag.getDouble("VelocityY"), z = tag.getDouble("VelocityZ");
            if (Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)) this.linearVelocity = new Vec3(x, y, z);
        }
    }

    private static double syncedNumber(CompoundTag tag, String key) {
        double value = tag.contains(key) ? tag.getDouble(key) : Double.NaN;
        return Double.isFinite(value) ? value : Double.NaN;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
