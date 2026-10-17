package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.worldui.WorldUiSurfaceOrientation;
import cn.or15.cargoverse.block.VehicleInstrumentTestBlock;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentMotion;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentType;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.WorldUiTargetCache;
import cn.or15.cargoverse.worldui.test.VehicleInstrumentTestWorldUi;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The fixture owns its Sable sampling and synchronization; readings are never saved as world data. */
public final class VehicleInstrumentTestBlockEntity extends BlockEntity implements WorldUiController {
    private static final Vec3 NO_VELOCITY = VehicleInstrumentMotion.UNAVAILABLE;
    private static final List<VehicleInstrumentType> MOTION_MODULES =
        List.of(VehicleInstrumentType.VERTICAL_SPEED, VehicleInstrumentType.TRACK_DEVIATION);
    private long nextSampleTick = Long.MIN_VALUE;
    private Vec3 linearVelocity = NO_VELOCITY;

    public VehicleInstrumentTestBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.VEHICLE_INSTRUMENT_TEST.get(), pos, state);
    }

    public Vec3 linearVelocity() {
        return this.linearVelocity;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, VehicleInstrumentTestBlockEntity fixture) {
        long now = level.getGameTime();
        if (now < fixture.nextSampleTick) return;
        var containing = Sable.HELPER.getContaining(level, pos);
        ServerSubLevel vehicle = containing instanceof ServerSubLevel body && !body.isRemoved() ? body : null;
        int interval = VehicleInstrumentSampling.MOTION_INTERVAL;
        fixture.nextSampleTick = VehicleInstrumentSampling.nextTick(now,
            VehicleInstrumentSampling.phase(vehicle, pos, interval), interval);
        Vec3 next = VehicleInstrumentSampling.velocity(vehicle, now);
        if (!VehicleInstrumentMotion.shouldSync(fixture.linearVelocity, next, MOTION_MODULES)) return;
        fixture.linearVelocity = next;
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }

    @Override
    public boolean isWorldUiStructureValid() {
        return getBlockState().getBlock() instanceof VehicleInstrumentTestBlock;
    }

    @Override
    public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        return WorldUiTargetCache.snapshot(this,
            VehicleInstrumentTestWorldUi.DEFINITION_ID, 0L, 0, this::createWorldUiSurfaces);
    }

    private List<SurfaceAnchor> createWorldUiSurfaces() {
        var front = getBlockState().getValue(VehicleInstrumentTestBlock.FACING);
        var rightDirection = WorldUiSurfaceOrientation.right(front);
        Vec3 right = new Vec3(rightDirection.getStepX(), 0, rightDirection.getStepZ());
        Vec3 down = new Vec3(0, -1, 0);
        Vec3 normal = new Vec3(front.getStepX(), 0, front.getStepZ());
        Vec3 topLeft = Vec3.atCenterOf(this.worldPosition).add(normal.scale(0.501D))
            .subtract(right.scale(VehicleInstrumentTestWorldUi.WORLD_WIDTH * 0.5D))
            .subtract(down.scale(VehicleInstrumentTestWorldUi.WORLD_HEIGHT * 0.5D));
        var anchor = new SurfaceAnchor(this.worldPosition, VehicleInstrumentTestWorldUi.MAIN_SURFACE_ID,
            topLeft, right, down, normal,
            VehicleInstrumentTestWorldUi.WORLD_WIDTH, VehicleInstrumentTestWorldUi.WORLD_HEIGHT,
            VehicleInstrumentTestWorldUi.CANVAS_WIDTH, VehicleInstrumentTestWorldUi.CANVAS_HEIGHT, front);
        return List.of(anchor);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (Double.isFinite(this.linearVelocity.x)) {
            tag.putDouble("VelocityX", this.linearVelocity.x);
            tag.putDouble("VelocityY", this.linearVelocity.y);
            tag.putDouble("VelocityZ", this.linearVelocity.z);
        }
        return tag;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.linearVelocity = NO_VELOCITY;
        if (tag.contains("VelocityX") && tag.contains("VelocityY") && tag.contains("VelocityZ")) {
            double x = tag.getDouble("VelocityX");
            double y = tag.getDouble("VelocityY");
            double z = tag.getDouble("VelocityZ");
            if (Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)) {
                this.linearVelocity = new Vec3(x, y, z);
            }
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
