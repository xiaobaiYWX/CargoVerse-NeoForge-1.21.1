package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.EnclosureCoreBlock;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.playertrade.enclosure.EnclosureAreas;
import cn.or15.cargoverse.playertrade.enclosure.EnclosureDoorMotion;
import cn.or15.cargoverse.playertrade.enclosure.EnclosureReleaseVisibility;
import cn.or15.cargoverse.playertrade.enclosure.EnclosureRegion;
import cn.or15.cargoverse.registry.ModBlockEntities;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A native-entity storage endpoint. Topology is derived from blocks, never persisted as a second authority. */
public final class EnclosureCoreBlockEntity extends BlockEntity implements PlayerTradePointBoundComponent, cn.or15.cargoverse.worldui.WorldUiController {
    private UUID tradePointId, ownerId;
    private UUID placedBy;
    private int displayPerimeter,displayArea;
    private boolean displayComplete;
    private long uiRevision;
    private EnclosureDoorMotion doorMotion;
    private long intakeSmokeTick = -1;
    private final IntArrayList stagedEntityIds = new IntArrayList();

    public float doorOpening(float partialTick) {
        return level == null ? 0 : doorOpening(level.getGameTime(), partialTick);
    }

    public float doorOpening(long tick, float partialTick) {
        return doorMotion == null ? 0 : doorMotion.opening(tick, partialTick);
    }

    public long startReleaseAnimation(List<Mob> mobs) {
        return startDoorAnimation(mobs);
    }

    public void startIntakeAnimation() {
        intakeSmokeTick = Math.max(level.getGameTime(), startDoorAnimation(List.of()));
    }

    private long startDoorAnimation(List<Mob> mobs) {
        long now = level.getGameTime();
        var previous = doorMotion;
        if (previous == null || now >= previous.release()) stagedEntityIds.clear();
        doorMotion = EnclosureDoorMotion.begin(now, previous);
        if (doorMotion != previous && now < doorMotion.release()) playDoorSound(SoundEvents.IRON_DOOR_OPEN);
        if (now < doorMotion.release()) {
            for (var mob : mobs) stagedEntityIds.add(mob.getId());
        }
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        return doorMotion.release();
    }
    private void playDoorSound(SoundEvent sound) {
        var rear = getBlockState().getValue(EnclosureCoreBlock.FACING).getOpposite();
        level.playSound(null, worldPosition.relative(rear), sound, SoundSource.BLOCKS, 1, 1);
    }

    private void tickDoors(ServerLevel server, long now) {
        if (doorMotion == null) return;
        if (intakeSmokeTick >= 0 && now >= intakeSmokeTick) {
            intakeSmokeTick = -1;
            if (now < doorMotion.close()) emitIntakeSmoke(server);
        }
        if (now == doorMotion.close()) playDoorSound(SoundEvents.IRON_DOOR_CLOSE);
        if (doorMotion.finished(now)) {
            doorMotion = null;
            stagedEntityIds.clear();
        }
    }

    private void emitIntakeSmoke(ServerLevel server) {
        var rear = getBlockState().getValue(EnclosureCoreBlock.FACING).getOpposite();
        var outward = Vec3.atLowerCornerOf(rear.getNormal());
        var doorway = Vec3.atBottomCenterOf(worldPosition).add(outward.scale(1.45)).add(0, 0.9, 0);
        for (int row = 0; row < 3; row++) {
            for (int column = -1; column <= 1; column++) {
                double spread = column * 0.58;
                var origin = doorway.add(outward.scale(1.1 + row * 0.32))
                    .add(outward.z * spread, (row - 1) * 0.36, -outward.x * spread);
                var velocity = doorway.subtract(origin).scale(0.18);
                // A zero count sends one cloud with explicit velocity toward the doorway.
                server.sendParticles(ParticleTypes.CLOUD, origin.x, origin.y, origin.z,
                    0, velocity.x, velocity.y, velocity.z, 1);
            }
        }
    }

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
        long now = level.getGameTime();
        core.tickDoors((ServerLevel) level, now);
        if(Math.floorMod(now+pos.asLong(),10)!=0)return;
        var region=core.region();boolean complete=region!=null;int perimeter=complete?region.boundary().size():0;int area=complete?region.columnCount():0;
        if(core.displayComplete==complete && core.displayPerimeter==perimeter && core.displayArea==area)return;
        core.displayComplete=complete;core.displayPerimeter=perimeter;core.displayArea=area;core.uiRevision++;
        level.sendBlockUpdated(pos,state,state,Block.UPDATE_CLIENTS);
    }
    public EnclosureCoreBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.ENCLOSURE_CORE.get(), pos, state); }
    @Override public PlayerTradePointComponentType componentType() { return PlayerTradePointComponentType.ENCLOSURE_CORE; }
    @Override public UUID tradePointId() { return tradePointId; }
    @Override public UUID placedBy() { return placedBy; }

    @Override public void recordPlacement(UUID playerId) {
        if (placedBy == null) {
            placedBy = playerId;
            setChanged();
        }
    }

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
        tag.putInt("DisplayArea",displayArea);tag.putInt("DisplayPerimeter",displayPerimeter);tag.putBoolean("DisplayComplete",displayComplete);tag.putLong("UiRevision",uiRevision);
        if (doorMotion != null && level != null && !doorMotion.finished(level.getGameTime())) {
            tag.put("DoorMotion", doorMotion.write());
            if (level.getGameTime() < doorMotion.release()) tag.putIntArray("StagedEntities", stagedEntityIds.toIntArray());
        }
        return tag;
    }
    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (tradePointId != null) tag.putUUID("TradePointId", tradePointId);
        if (ownerId != null) tag.putUUID("OwnerId", ownerId);
        if (placedBy != null) tag.putUUID("PlacedBy", placedBy);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        doorMotion = tag.contains("DoorMotion") ? EnclosureDoorMotion.read(tag.getCompound("DoorMotion")) : null;
        if (doorMotion != null && level != null && level.isClientSide)
            EnclosureReleaseVisibility.stage(level, tag.getIntArray("StagedEntities"), doorMotion.release());
        tradePointId = tag.hasUUID("TradePointId") ? tag.getUUID("TradePointId") : null;
        ownerId = tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : null;
        placedBy = tag.hasUUID("PlacedBy") ? tag.getUUID("PlacedBy") : null;
        displayArea=tag.getInt("DisplayArea");displayPerimeter=tag.getInt("DisplayPerimeter");displayComplete=tag.getBoolean("DisplayComplete");uiRevision=tag.getLong("UiRevision");
    }
}
