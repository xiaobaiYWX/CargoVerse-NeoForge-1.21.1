package cn.or15.cargoverse.playertrade;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.*;
/** Explicit nearby station selection; physical logistics never grants binding rights. */
public final class PlayerTradeStationBinding {
    public static boolean inRange(PlayerTradePointBlockEntity core,BlockPos pos) {
        double radius=cn.or15.cargoverse.config.CargoVerseConfig.playerTradeBindingRange.get();
        return core.getBlockPos().distSqr(pos)<=radius*radius;
    }
    public static List<PlayerTradePointBlockEntity> nearby(ServerPlayer player,BlockPos pos) {
        var level=player.serverLevel();double radius=cn.or15.cargoverse.config.CargoVerseConfig.playerTradeBindingRange.get();
        return PlayerTradePointSavedData.get(level).nearby(level.dimension().location().toString(),pos,(int)radius).stream()
            .filter(e->e.dimensionId().equals(level.dimension().location().toString())&&e.pos().distSqr(pos)<=radius*radius)
            // Discovery lists loaded registered cores regardless of access or structural readiness.
            // Binding performs the stronger validation; never load chunks to populate this UI.
            .filter(e->level.getChunkSource().hasChunk(e.pos().getX()>>4,e.pos().getZ()>>4))
            .map(e->level.getBlockEntity(e.pos()) instanceof cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity core
                && e.id().equals(core.tradePointId()) ? core : null)
            .filter(Objects::nonNull).limit(128).toList();
    }
    public static boolean bind(ServerPlayer player,BlockEntity entity,UUID id) {
        if(player==null||entity==null||player.isSpectator()||!player.isAlive()||player.level()!=entity.getLevel()
            ||player.distanceToSqr(entity.getBlockPos().getCenter())>64
            ||player.serverLevel().getBlockEntity(entity.getBlockPos())!=entity
            ||!(entity instanceof PlayerTradePointBoundComponent component)||!PlayerTradeFacilityAccess.isStatic(entity.getLevel(),entity.getBlockPos()))return false;
        UUID old=component.tradePointId();
        var index=PlayerTradePointSavedData.get(player.serverLevel());
        var previous=index.resolve(player.serverLevel(),old);
        if(old!=null && (previous==null ? !player.getUUID().equals(component.ownerId()):!previous.canManage(player)))return false;
        var next=id==null?null:index.resolve(player.serverLevel(),id);
        if(id!=null&&(next==null||!next.isAvailable()||!next.canManage(player)||!inRange(next,entity.getBlockPos())))return false;
        if(Objects.equals(old,id))return true;
        if(next!=null&&!next.acceptsComponent(component.componentType(),entity.getBlockPos()))return false;
        if(previous!=null)previous.unbindComponent(component.componentType(),entity.getBlockPos());
        if(old!=null)component.clearBindingFromCore(old);
        return next==null || component.bindTo(next);
    }
    public static boolean canManage(ServerPlayer player,BlockEntity entity) {
        if(!(entity instanceof PlayerTradePointBoundComponent component))return false;
        if(component.tradePointId()==null)return true;
        var core=PlayerTradePointSavedData.get(player.serverLevel()).resolve(player.serverLevel(),component.tradePointId());
        return core!=null?core.canManage(player):player.getUUID().equals(component.ownerId());
    }
    private PlayerTradeStationBinding() {}
}
