package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.rail.StraightRailTrolleys;
import cn.or15.cargoverse.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A trolley registers once; the track remains an ordinary, unticked block. */
public final class CargoRailTrolleyBlockEntity extends BlockEntity {
    private StraightRailTrolleys.Target savedTarget;

    public CargoRailTrolleyBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CARGO_RAIL_TROLLEY.get(), pos, state);
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) StraightRailTrolleys.register(server, this);
    }
    @Override public void setRemoved() {
        if (level instanceof ServerLevel server) StraightRailTrolleys.unregister(server, this);
        super.setRemoved();
    }
    @Override public void onChunkUnloaded() {
        if (level instanceof ServerLevel server) StraightRailTrolleys.unregister(server, this);
        super.onChunkUnloaded();
    }
    public StraightRailTrolleys.Target savedTarget() { return savedTarget; }
    public void remember(StraightRailTrolleys.Target target) {
        if (java.util.Objects.equals(savedTarget, target)) return;
        savedTarget = target;
        setChanged();
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (savedTarget == null) return;
        CompoundTag rail = new CompoundTag();
        rail.putLong("Pos", savedTarget.pos().asLong());
        rail.putUUID("Body", savedTarget.bodyId());
        rail.putString("Axis", savedTarget.axis().getName());
        rail.putString("Facing", savedTarget.facing().getName());
        tag.put("StraightRail", rail);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        savedTarget = null;
        if (!tag.contains("StraightRail")) return;
        CompoundTag rail = tag.getCompound("StraightRail");
        Direction.Axis axis = Direction.Axis.byName(rail.getString("Axis"));
        Direction facing = Direction.byName(rail.getString("Facing"));
        if (axis != null && facing != null && axis != facing.getAxis() && rail.hasUUID("Body"))
            savedTarget = new StraightRailTrolleys.Target(BlockPos.of(rail.getLong("Pos")),
                rail.getUUID("Body"), axis, facing);
    }
}
