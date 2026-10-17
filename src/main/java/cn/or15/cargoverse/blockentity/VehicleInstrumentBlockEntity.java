package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.VehicleInstrumentBlock;
import cn.or15.cargoverse.block.VehicleInstrumentBaseBlock;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentModules;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentMotion;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentType;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.WorldUiTargetCache;
import cn.or15.cargoverse.worldui.vehicle.VehicleInstrumentWorldUi;
import cn.or15.cargoverse.worldui.vehicle.VehicleLoadMeterWorldUi;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Production housing host: samples only its containing body, never nearby vehicles or saved readings. */
public final class VehicleInstrumentBlockEntity extends BlockEntity implements WorldUiController {
    private static final Vec3 NO_VELOCITY = VehicleInstrumentMotion.UNAVAILABLE;
    private final VehicleInstrumentModules modules;
    private Vec3 linearVelocity = NO_VELOCITY;
    private long nextSampleTick = Long.MIN_VALUE;
    private double totalMass = Double.NaN;
    private double maximumLift = Double.NaN;
    private double airPressurePercent = Double.NaN;
    private double altitudeMeters = Double.NaN;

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

    public boolean canAddModule() {
        return !isRemoved() && getBlockState().getBlock() instanceof VehicleInstrumentBaseBlock && !this.modules.isFull();
    }

    public boolean addModule(VehicleInstrumentType type) {
        if (this.level == null || this.level.isClientSide || !canAddModule() || !this.modules.add(type)) return false;
        setChanged();
        this.nextSampleTick = Long.MIN_VALUE;
        updateModuleCount();
        this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }

    private void updateModuleCount() {
        if (getBlockState().hasProperty(VehicleInstrumentBaseBlock.INSTRUMENTS)
                && getBlockState().getValue(VehicleInstrumentBaseBlock.INSTRUMENTS) != this.modules.size()) {
            this.level.setBlock(this.worldPosition, getBlockState().setValue(VehicleInstrumentBaseBlock.INSTRUMENTS, this.modules.size()),
                Block.UPDATE_ALL);
        }
    }

    /** Server-side extraction transfers one item; removing the whole housing still drains only what remains. */
    public ItemStack removeNextModule() {
        if (this.level == null || this.level.isClientSide || isRemoved()
                || !(getBlockState().getBlock() instanceof VehicleInstrumentBaseBlock)) return ItemStack.EMPTY;
        var type = this.modules.removeFirst();
        if (type == null) return ItemStack.EMPTY;
        setChanged();
        this.nextSampleTick = Long.MIN_VALUE;
        updateModuleCount();
        this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        return moduleStack(type);
    }

    private static ItemStack moduleStack(VehicleInstrumentType type) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, type.id())));
    }

    public void dropModules() {
        if (this.level == null || this.level.isClientSide) return;
        var installed = this.modules.drain();
        for (var type : installed) {
            Block.popResource(this.level, this.worldPosition, moduleStack(type));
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
                .setValue(VehicleInstrumentBaseBlock.INSTRUMENTS, installed.size()), Block.UPDATE_ALL)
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
    public double altitudeMeters() { return this.altitudeMeters; }

    public static void serverTick(Level level, BlockPos pos, BlockState state, VehicleInstrumentBlockEntity instrument) {
        long now = level.getGameTime();
        if (now < instrument.nextSampleTick || !(level instanceof ServerLevel server)) return;
        boolean load = instrument.isLoadMeter();
        boolean velocity = instrument.modules.needsVelocity();
        boolean pressure = instrument.modules.contains(VehicleInstrumentType.AIR_PRESSURE);
        boolean altitude = instrument.modules.contains(VehicleInstrumentType.ALTITUDE);
        if (!load && !velocity && !pressure && !altitude) {
            instrument.nextSampleTick = now + VehicleInstrumentSampling.INFORMATION_INTERVAL;
            return;
        }
        var containing = Sable.HELPER.getContaining(level, pos);
        ServerSubLevel vehicle = containing instanceof ServerSubLevel body && !body.isRemoved() ? body : null;
        int interval = load ? VehicleInstrumentSampling.INFORMATION_INTERVAL : VehicleInstrumentSampling.MOTION_INTERVAL;
        instrument.nextSampleTick = VehicleInstrumentSampling.nextTick(now,
            VehicleInstrumentSampling.phase(vehicle, pos, interval), interval);
        boolean changed;
        if (load) {
            changed = instrument.sampleLoadMeter(vehicle, now);
        } else {
            changed = velocity && instrument.sampleVelocity(vehicle, now);
            if (pressure || altitude) {
                var point = containing instanceof ServerSubLevel body && body.isRemoved()
                    ? null : worldPosition(pos, vehicle);
                if (pressure) changed |= instrument.sampleAirPressure(level, point);
                if (altitude) changed |= instrument.sampleAltitude(point);
            }
        }
        if (changed) instrument.syncReadings(server);
    }

    private boolean sampleVelocity(ServerSubLevel vehicle, long now) {
        Vec3 next = VehicleInstrumentSampling.velocity(vehicle, now);
        if (!VehicleInstrumentMotion.shouldSync(this.linearVelocity, next, this.modules.entries())) return false;
        this.linearVelocity = next;
        return true;
    }

    private boolean sampleLoadMeter(ServerSubLevel vehicle, long now) {
        var next = VehicleInstrumentSampling.load(vehicle, now);
        if (Double.compare(this.totalMass, next.mass()) == 0 && Double.compare(this.maximumLift, next.lift()) == 0) return false;
        this.totalMass = next.mass();
        this.maximumLift = next.lift();
        return true;
    }

    private static Vector3d worldPosition(BlockPos pos, ServerSubLevel vehicle) {
        Vector3d point = new Vector3d(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
        if (vehicle != null) vehicle.logicalPose().transformPosition(point);
        return point.isFinite() ? point : null;
    }

    private boolean sampleAltitude(Vector3d point) {
        double next = point == null ? Double.NaN : Math.round(point.y);
        if (Double.compare(this.altitudeMeters, next) == 0) return false;
        this.altitudeMeters = next;
        return true;
    }

    private boolean sampleAirPressure(Level level, Vector3d point) {
        // Sable supplies a relative coefficient, not pascals. Each panel keeps its own physical altitude.
        double pressure = point == null ? Double.NaN : DimensionPhysicsData.getAirPressure(level, point);
        double pressurePercent = Double.isFinite(pressure) && pressure >= 0 ? Math.rint(pressure * 100.0D) : Double.NaN;
        if (Double.compare(this.airPressurePercent, pressurePercent) == 0) return false;
        this.airPressurePercent = pressurePercent;
        return true;
    }

    /** Telemetry does not mark blocks changed, resend module configuration, or produce block-state packets. */
    private void syncReadings(ServerLevel level) {
        // Sable's ChunkMap hook resolves plot chunks to the players tracking that physical structure.
        var viewers = level.getChunkSource().chunkMap.getPlayers(new ChunkPos(this.worldPosition), false);
        if (viewers.isEmpty()) return;
        var packet = ClientboundBlockEntityDataPacket.create(this,
            (blockEntity, registries) -> ((VehicleInstrumentBlockEntity) blockEntity).readingsTag());
        for (var player : viewers) player.connection.send(packet);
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
        CompoundTag tag = readingsTag();
        writeModules(tag);
        return tag;
    }

    private CompoundTag readingsTag() {
        CompoundTag tag = new CompoundTag();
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
        if (this.modules.contains(VehicleInstrumentType.ALTITUDE) && Double.isFinite(this.altitudeMeters)) {
            tag.putDouble("AltitudeMeters", this.altitudeMeters);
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
        this.altitudeMeters = this.modules.contains(VehicleInstrumentType.ALTITUDE)
            ? syncedNumber(tag, "AltitudeMeters") : Double.NaN;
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
