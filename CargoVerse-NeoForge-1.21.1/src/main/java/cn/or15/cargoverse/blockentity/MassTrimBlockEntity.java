package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.MassTrimBlock;
import cn.or15.cargoverse.physics.MassTrimSettings;
import cn.or15.cargoverse.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class MassTrimBlockEntity extends BlockEntity {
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
        tag.put("MassMapping", settings.save());
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        settings = MassTrimSettings.load(tag.getCompound("MassMapping"));
    }
}
