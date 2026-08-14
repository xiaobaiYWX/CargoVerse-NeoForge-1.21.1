package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.HeavyConnectionPointBlock;
import cn.or15.cargoverse.block.HeavyDockingOrientation;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Passive endpoint used exclusively by the heavy docking system. */
public final class HeavyConnectionPointBlockEntity extends SmartBlockEntity
    implements DockingEndpoint {
    public HeavyConnectionPointBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HEAVY_CONNECTION_POINT.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  HeavyConnectionPointBlockEntity point) {
        point.tick();
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level instanceof ServerLevel serverLevel) {
            RotaryDockingLegacyOrientation.repair(this, serverLevel);
            RotaryDockingPortIndex.register(serverLevel, this);
        }
    }

    @Override
    public void remove() {
        if (this.level instanceof ServerLevel serverLevel) {
            RotaryDockingPortIndex.pointRemoved(serverLevel, this);
        }
        super.remove();
    }

    @Override
    public BlockPos dockingBlockPos() {
        return this.worldPosition;
    }

    @Override
    public Direction dockingFacing() {
        return this.getBlockState().getValue(HeavyConnectionPointBlock.FACING);
    }

    @Override
    public Direction bearingAxis() {
        return this.dockingFacing();
    }

    Direction dockingUp() {
        return HeavyDockingOrientation.resolvedUp(this.dockingFacing(),
            this.getBlockState().getValue(HeavyConnectionPointBlock.MOUNT_FACE));
    }

    @Override
    public Vec3 dockingSurfacePosition() {
        return RotaryDockingGeometry.connectionPointBearingPosition(
            this.worldPosition, this.dockingFacing(), this.dockingUp());
    }

    @Override
    public SubLevel dockingSubLevel() {
        return this.level == null ? null : Sable.HELPER.getContaining(this.level, this.worldPosition);
    }

}
