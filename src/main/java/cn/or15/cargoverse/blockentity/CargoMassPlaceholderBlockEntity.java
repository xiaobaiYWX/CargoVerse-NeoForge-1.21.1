package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class CargoMassPlaceholderBlockEntity extends BlockEntity {
    private static final String ASSIGNED_MASS_TAG = "AssignedMass";
    private static final double MAX_ASSIGNED_MASS = 1.0E12D;

    private double assignedMass;

    public CargoMassPlaceholderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CARGO_MASS_PLACEHOLDER.get(), pos, state);
    }

    public double getAssignedMass() {
        return assignedMass;
    }

    public void setAssignedMass(double assignedMass) {
        double sanitized = sanitize(assignedMass);
        if (Double.compare(this.assignedMass, sanitized) == 0) {
            return;
        }
        this.assignedMass = sanitized;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble(ASSIGNED_MASS_TAG, assignedMass);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        assignedMass = sanitize(tag.getDouble(ASSIGNED_MASS_TAG));
    }

    private static double sanitize(double mass) {
        if (!Double.isFinite(mass) || mass <= 0.0D) {
            return 0.0D;
        }
        return Math.min(mass, MAX_ASSIGNED_MASS);
    }
}
