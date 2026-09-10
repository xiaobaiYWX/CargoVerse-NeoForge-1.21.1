package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.fluid.PortableTankStorage;
import cn.or15.cargoverse.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/** World storage for a placed portable tank. */
public final class PortableTankBlockEntity extends BlockEntity {
    private static final String TANK_TAG = "Tank";

    private final FluidTank tank = new FluidTank(
        PortableTankStorage.CAPACITY, PortableTankStorage::accepts) {
        @Override
        protected void onContentsChanged() {
            markUpdated();
        }
    };

    public PortableTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PORTABLE_TANK.get(), pos, state);
    }

    public FluidTank tank() {
        return this.tank;
    }

    public void setFluid(FluidStack fluid) {
        this.tank.setFluid(PortableTankStorage.normalizedCopy(fluid));
        markUpdated();
    }

    @Override
    protected void saveAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(TANK_TAG, this.tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tank.readFromNBT(registries, tag.getCompound(TANK_TAG));
        this.tank.setFluid(PortableTankStorage.normalizedCopy(
            this.tank.getFluid()));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag,
                                HolderLookup.Provider registries) {
        loadAdditional(tag, registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection,
                             ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        CompoundTag tag = packet.getTag();
        if (tag != null) handleUpdateTag(tag, registries);
    }

    private void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(),
                getBlockState(), 3);
        }
    }
}
