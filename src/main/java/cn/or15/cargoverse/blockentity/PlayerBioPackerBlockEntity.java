package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerBioPackerBlock;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registry.ModBlockEntities;
import java.util.Arrays;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Owns a recognition area, not entities or an inventory copy. */
public final class PlayerBioPackerBlockEntity extends BlockEntity implements PlayerTradeAreaController {
    private UUID tradePointId, ownerId, areaId;
    private BlockPos[] corners = new BlockPos[0];
    public PlayerBioPackerBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.PLAYER_BIO_PACKER.get(), pos, state); }
    @Override public PlayerTradePointComponentType componentType() { return PlayerTradePointComponentType.BIO_PACKER; }
    @Override public UUID tradePointId() { return tradePointId; }
    @Override public UUID ownerId() { return ownerId; }
    @Override public UUID areaId() { return areaId; }
    @Override public BlockPos[] areaCorners() { return corners.clone(); }
    @Override public PlayerTradeAreaType areaType() { return PlayerTradeAreaType.BIOLOGICAL; }
    @Override public cn.or15.cargoverse.locator.CargoLocatorType locatorType() { return cn.or15.cargoverse.locator.CargoLocatorType.LOADING; }
    @Override public BlockPos markerGroundPosition() {
        return PlayerBioPackerBlock.Part.RIGHT.position(worldPosition, getBlockState().getValue(PlayerBioPackerBlock.FACING));
    }
    @Override public boolean isWorldUiStructureValid() { return level != null && PlayerBioPackerBlock.isComplete(level, worldPosition, getBlockState()); }
    @Override public boolean isAreaFormed() { return areaId != null && corners.length == 4; }
    @Override public AABB areaBounds() { return isAreaFormed() ? PlayerTradeAreaGeometry.bounds(corners) : new AABB(worldPosition); }
    @Override public void formArea(UUID id, BlockPos[] values) {
        areaId=id; corners=Arrays.stream(values).map(BlockPos::immutable).toArray(BlockPos[]::new);
        if (level instanceof ServerLevel server && tradePointId != null) PlayerTradeAreaSavedData.get(server).bind(id,tradePointId);
        updated();
    }
    @Override public void clearArea(UUID expected) {
        if (expected != null && !expected.equals(areaId)) return;
        areaId=null; corners=new BlockPos[0]; updated();
    }
    public PlayerTradePointBlockEntity core() {
        if (!(level instanceof ServerLevel server) || !PlayerTradeFacilityAccess.isStatic(level,worldPosition)) return null;
        var core=PlayerTradePointSavedData.get(server).resolve(server,tradePointId);
        return core != null && core.isBoundComponent(componentType(),worldPosition) ? core : null;
    }
    @Override public boolean bindTo(PlayerTradePointBlockEntity next) {
        if (!(level instanceof ServerLevel server) || !isWorldUiStructureValid()
            || !PlayerTradeFacilityAccess.isStatic(level,worldPosition) || next==null || !next.isAvailable()
            || tradePointId!=null || !next.bindComponent(componentType(),worldPosition)) return false;
        tradePointId=next.tradePointId(); ownerId=next.ownerId();
        if(isAreaFormed()) PlayerTradeAreaSavedData.get(server).bind(areaId,tradePointId);
        updated(); return true;
    }
    public void unbind() {
        if (level instanceof ServerLevel server) {
            var core=PlayerTradePointSavedData.get(server).resolve(server,tradePointId);
            if(core!=null) core.unbindComponent(componentType(),worldPosition);
        }
        if(tradePointId!=null) clearBindingFromCore(tradePointId);
    }
    @Override public void clearBindingFromCore(UUID expected) {
        if(expected==null || !expected.equals(tradePointId)) return;
        if(level instanceof ServerLevel server && isAreaFormed()) PlayerTradeAreaSavedData.get(server).unbind(areaId,tradePointId);
        tradePointId=null; ownerId=null; updated();
    }
    @Override public void onLoad() {
        super.onLoad();
        if(!(level instanceof ServerLevel server) || !PlayerTradeFacilityAccess.isStatic(level,worldPosition)) return;
        if(tradePointId!=null && !PlayerTradePointSavedData.get(server).contains(tradePointId)) clearBindingFromCore(tradePointId);
        PlayerTradeLogisticsNetwork.get(server).reconcile(server,this);
    }
    public static void serverTick(Level level, BlockPos pos, BlockState state, PlayerBioPackerBlockEntity packer) {
        if((level.getGameTime()+pos.asLong())%20==0) PlayerTradeAreaFormationService.reconcile(packer);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag,registries);
        if(tradePointId!=null) tag.putUUID("TradePointId",tradePointId);
        if(ownerId!=null) tag.putUUID("OwnerId",ownerId);
        if(isAreaFormed()) { tag.putUUID("AreaId",areaId); tag.putLongArray("Corners",Arrays.stream(corners).mapToLong(BlockPos::asLong).toArray()); }
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag,registries);
        tradePointId=tag.hasUUID("TradePointId")?tag.getUUID("TradePointId"):null;
        ownerId=tag.hasUUID("OwnerId")?tag.getUUID("OwnerId"):null;
        long[] positions=tag.getLongArray("Corners");
        areaId=tag.hasUUID("AreaId") && positions.length==4?tag.getUUID("AreaId"):null;
        corners=areaId==null?new BlockPos[0]:Arrays.stream(positions).mapToObj(BlockPos::of).toArray(BlockPos[]::new);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    private void updated() { setChanged(); if(level!=null) level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3); }
}
