package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.cargo.CargoDecalPresentation;
import cn.or15.cargoverse.registry.ModBlockEntities;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/** Persistent zero-mass display component. No ticker, inventory or independent rendering loop. */
public final class CargoDecalAnchorBlockEntity extends BlockEntity {
    public static final ModelProperty<BlockState> DISPLAY=new ModelProperty<>();
    private long containerId, revision;
    private ResourceLocation artwork;
    private volatile ModelData modelData=ModelData.EMPTY;
    public CargoDecalAnchorBlockEntity(BlockPos pos,BlockState state) { super(ModBlockEntities.CARGO_DECAL_ANCHOR.get(),pos,state); }
    public long containerId() { return containerId; }
    public long revision() { return revision; }
    public ResourceLocation artwork() { return artwork; }
    public void unbind() { containerId=0; artwork=null; revision=0; changed(); }
    /** Binding is explicit at assembly; ordinary placed blocks cannot silently join a container. */
    public void bind(long id) { if(id<=0) throw new IllegalArgumentException("Invalid container binding"); containerId=id; revision=0; artwork=null; changed(); }
    public boolean updateDisplay(long id,ResourceLocation picture) {
        if(containerId!=id || id<=0 || java.util.Objects.equals(artwork,picture)) return false;
        artwork=picture; revision=Math.addExact(revision,1); changed(); return true;
    }
    private void changed() {
        modelData=containerId>0?ModelData.builder().with(DISPLAY,CargoDecalPresentation.resolve(getBlockState(),artwork)).build():ModelData.EMPTY;
        setChanged();
        if(level!=null) {
            if(level.isClientSide) requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
        }
    }
    @Override public ModelData getModelData() { return modelData; }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.saveAdditional(tag,registries); tag.putLong("ContainerId",containerId); tag.putLong("Revision",revision);
        if(artwork!=null) tag.putString("Artwork",artwork.toString());
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.loadAdditional(tag,registries);
        long id=Math.max(0,tag.getLong("ContainerId")),version=Math.max(0,tag.getLong("Revision"));
        if(level!=null && level.isClientSide && id==containerId && version<revision) return;
        containerId=id; revision=version; artwork=ResourceLocation.tryParse(tag.getString("Artwork"));
        modelData=containerId>0?ModelData.builder().with(DISPLAY,CargoDecalPresentation.resolve(getBlockState(),artwork)).build():ModelData.EMPTY;
    }
    @Override public void handleUpdateTag(CompoundTag tag,HolderLookup.Provider registries) {
        loadAdditional(tag,registries); if(level!=null) { requestModelDataUpdate(); level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS); }
    }
    @Override public void onDataPacket(net.minecraft.network.Connection connection,ClientboundBlockEntityDataPacket packet,HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(),registries);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
