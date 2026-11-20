package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.playertrade.enclosure.EnclosureAreas;
import cn.or15.cargoverse.playertrade.enclosure.EnclosureRegion;
import cn.or15.cargoverse.registry.ModBlockEntities;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A native-entity storage endpoint. Topology is derived from blocks, never persisted as a second authority. */
public final class EnclosureCoreBlockEntity extends BlockEntity implements PlayerTradePointBoundComponent, cn.or15.cargoverse.worldui.WorldUiController {
    private UUID tradePointId, ownerId;
    private int displayPerimeter,displayArea;
    private boolean displayComplete;
    private long uiRevision;
    private cn.or15.cargoverse.worldui.WorldUiTargetSnapshot cachedTarget;
    private BlockState targetState;
    public int displayPerimeter() { return displayPerimeter; }
    public int displayArea() { return displayArea; }
    public int displayCapacity() { return displayArea/EnclosureRegion.AREA_PER_CREATURE; }
    public boolean displayComplete() { return displayComplete; }
    @Override public boolean isWorldUiStructureValid() {
        return level!=null && cn.or15.cargoverse.block.EnclosureCoreBlock.isComplete(level,worldPosition,getBlockState());
    }
    @Override public cn.or15.cargoverse.worldui.WorldUiTargetSnapshot worldUiTargetSnapshot() {
        if(cachedTarget==null || cachedTarget.revision()!=uiRevision || targetState!=getBlockState()) {
            targetState=getBlockState();
            cachedTarget=new cn.or15.cargoverse.worldui.WorldUiTargetSnapshot(worldPosition,
                cn.or15.cargoverse.worldui.terminal.EnclosureCoreWorldUi.ID,uiRevision,
                cn.or15.cargoverse.worldui.terminal.EnclosureCoreWorldUi.surfaces(worldPosition,targetState.getValue(cn.or15.cargoverse.block.EnclosureCoreBlock.FACING)));
        }
        return cachedTarget;
    }
    public static void serverTick(net.minecraft.world.level.Level level,BlockPos pos,BlockState state,EnclosureCoreBlockEntity core) {
        if(Math.floorMod(level.getGameTime()+pos.asLong(),10)!=0)return;
        var region=core.region();boolean complete=region!=null;int perimeter=complete?region.boundary().size():0;int area=complete?region.columnCount():0;
        if(core.displayComplete==complete && core.displayPerimeter==perimeter && core.displayArea==area)return;
        core.displayComplete=complete;core.displayPerimeter=perimeter;core.displayArea=area;core.uiRevision++;
        level.sendBlockUpdated(pos,state,state,Block.UPDATE_CLIENTS);
    }
    public EnclosureCoreBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.ENCLOSURE_CORE.get(), pos, state); }
    @Override public PlayerTradePointComponentType componentType() { return PlayerTradePointComponentType.ENCLOSURE_CORE; }
    @Override public UUID tradePointId() { return tradePointId; }
    @Override public UUID ownerId() { return ownerId; }
    public EnclosureRegion region() {
        return !isRemoved() && level instanceof ServerLevel server ? EnclosureAreas.resolve(server, worldPosition).region() : null;
    }
    public boolean isAreaUsable() { return region() != null; }
    public PlayerTradePointBlockEntity core() {
        if (!(level instanceof ServerLevel server) || !PlayerTradeFacilityAccess.isStatic(level, worldPosition)) return null;
        var core = PlayerTradePointSavedData.get(server).resolve(server, tradePointId);
        return core != null && core.isBoundComponent(componentType(), worldPosition) ? core : null;
    }
    @Override public boolean bindTo(PlayerTradePointBlockEntity next) {
        if (!(level instanceof ServerLevel) || !PlayerTradeFacilityAccess.isStatic(level, worldPosition)
            || next == null || !next.isAvailable() || tradePointId != null || !next.bindComponent(componentType(), worldPosition)) return false;
        tradePointId = next.tradePointId(); ownerId = next.ownerId(); setChanged(); return true;
    }
    public void unbind() {
        if (level instanceof ServerLevel server) {
            var core = PlayerTradePointSavedData.get(server).resolve(server, tradePointId);
            if (core != null) core.unbindComponent(componentType(), worldPosition);
        }
        if (tradePointId != null) clearBindingFromCore(tradePointId);
    }
    @Override public void clearBindingFromCore(UUID expected) {
        if (expected == null || !expected.equals(tradePointId)) return;
        tradePointId = null; ownerId = null; setChanged();
    }
    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            EnclosureAreas.invalidate(server);
            if (tradePointId != null && !PlayerTradePointSavedData.get(server).contains(tradePointId)) clearBindingFromCore(tradePointId);
        }
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag=super.getUpdateTag(registries);
        tag.putInt("DisplayArea",displayArea);tag.putInt("DisplayPerimeter",displayPerimeter);tag.putBoolean("DisplayComplete",displayComplete);tag.putLong("UiRevision",uiRevision);return tag;
    }
    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (tradePointId != null) tag.putUUID("TradePointId", tradePointId);
        if (ownerId != null) tag.putUUID("OwnerId", ownerId);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tradePointId = tag.hasUUID("TradePointId") ? tag.getUUID("TradePointId") : null;
        ownerId = tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : null;
        displayArea=tag.getInt("DisplayArea");displayPerimeter=tag.getInt("DisplayPerimeter");displayComplete=tag.getBoolean("DisplayComplete");uiRevision=tag.getLong("UiRevision");
    }
}
