package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.MassTrimBlock;
import cn.or15.cargoverse.physics.MassTrimSettings;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.simibubi.create.api.schematic.nbt.PartialSafeNBT;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class MassTrimBlockEntity extends BlockEntity implements PartialSafeNBT {
    private MassTrimSettings settings = MassTrimSettings.DEFAULT;

    public MassTrimBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MASS_TRIM.get(), pos, state);
    }

    public MassTrimSettings settings() {
        return settings;
    }

    public void setSettings(MassTrimSettings settings) {
        if (this.settings.equals(settings)) return;
        this.settings = settings;
        setChanged();
        if (level != null && !level.isClientSide) {
            MassTrimBlock.updateMass(getBlockState(), level, worldPosition);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeSafe(tag, registries);
    }

    @Override public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("MassMapping", settings.save());
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        settings = MassTrimSettings.load(tag.getCompound("MassMapping"));
        if (level instanceof ServerLevel server) {
            // Create restores the mapping after placing the block state.
            setChanged();
            server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }
    }
}
