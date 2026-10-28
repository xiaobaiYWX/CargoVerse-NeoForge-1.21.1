package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.network.*;
import cn.or15.cargoverse.trademap.TradeMapWorldPosition;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Nearby read-only inspection, with owner-only, target-bound cargo destruction. */
public final class CargoInspectionService {
    public static final int REACH=8;
    private static final long SESSION_TIMEOUT_NANOS=30_000_000_000L,REFRESH_INTERVAL_NANOS=500_000_000L;
    private static final Map<ServerPlayer,Session> SESSIONS=new WeakHashMap<>();
    private static final Map<ServerPlayer,CargoInspectionQueryGate> QUERIES=new WeakHashMap<>();
    private CargoInspectionService(){}
    private static final class Session {
        final UUID token=UUID.randomUUID(); final BlockPos pos; final ResourceLocation dimension; final long id;
        final CargoInspectionHold hold=new CargoInspectionHold(); long touched=System.nanoTime();long refreshed;
        boolean hasRefreshed;
        Session(ServerPlayer p,BlockPos pos,long id){this.pos=pos.immutable();this.id=id;dimension=p.level().dimension().location();}
    }
    public static CargoContainerInstance accessible(ServerPlayer p,BlockPos pos) {
        if(p==null||p.isSpectator()||!CargoInfoAccess.isHoldingPda(p)||!ServerPacketValidation.loaded(p,pos)
            ||p.position().distanceToSqr(TradeMapWorldPosition.project(p.level(),Vec3.atCenterOf(pos)))>REACH*REACH)return null;
        // The use-block event already provides its validated target. A second server-side ray
        // can lag behind the client's aim or use a different physical-structure coordinate space.
        // Read-only HUD requests use the same loaded/range/asset checks, not a second ray.
        var repository=CargoInstanceRepository.get(p.serverLevel());
        var asset=repository.peekAt(pos);
        return asset==null||asset.physical()==null
            ||repository.isRemovalPending(asset.containerId())?null:asset;
    }
    public static void preview(ServerPlayer p,BlockPos pos) {
        if(!QUERIES.computeIfAbsent(p,ignored->new CargoInspectionQueryGate()).acquire(p.serverLevel().getGameTime()))return;
        var asset=accessible(p,pos);
        CargoInspectionView view=asset==null?null:CargoInspectionProjection.summary(p.serverLevel(),asset);
        PacketDistributor.sendToPlayer(p,new CargoInspectionPacket(p.level().dimension().location(),pos,
            CargoInspectionPacket.NONE,CargoInspectionPacket.NONE,false,view));
    }
    public static boolean open(ServerPlayer p,BlockPos pos) {
        var asset=accessible(p,pos);if(asset==null)return false;
        var session=new Session(p,pos,asset.containerId());SESSIONS.put(p,session);send(p,session,asset,true);return true;
    }
    public static void action(ServerPlayer p,CargoInspectionActionPacket packet) {
        var s=SESSIONS.get(p);if(s==null||!s.token.equals(packet.session()))return;
        if(packet.action()==CargoInspectionActionPacket.Action.CLOSE){SESSIONS.remove(p);return;}
        long now=System.nanoTime();
        var asset=s.dimension.equals(p.level().dimension().location())&&now>=s.touched&&now-s.touched<=SESSION_TIMEOUT_NANOS
            ?accessible(p,s.pos):null;
        if(asset==null||asset.containerId()!=s.id){SESSIONS.remove(p);send(p,s,null,false);return;}
        s.touched=now;
        switch(packet.action()) {
            case REFRESH -> {
                if(s.hasRefreshed&&now-s.refreshed<REFRESH_INTERVAL_NANOS)return;
                s.refreshed=now;s.hasRefreshed=true;
            }
            case CANCEL_CLEAR -> s.hold.cancel();
            case BEGIN_CLEAR -> {if(CargoInfoAccess.canClear(p.getUUID(),asset))s.hold.begin(now,fingerprint(asset));}
            case CONFIRM_CLEAR -> {
                asset=CargoInstanceRepository.get(p.serverLevel()).findById(s.id);
                if(asset==null){SESSIONS.remove(p);send(p,s,null,false);return;}
                boolean valid=s.hold.consume(packet.hold(),now,fingerprint(asset));
                if(valid&&CargoInfoAccess.canClear(p.getUUID(),asset))asset=clearCargo(p,asset);
            }
            default -> { }
        }
        send(p,s,asset,false);
    }
    private static CargoContainerInstance clearCargo(ServerPlayer player,CargoContainerInstance asset) {
        // Delete only the load. No payment, delivery reward or container dismantling.
        var level=player.serverLevel();
        cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData.get(level).recordCargoLoss(asset.ownerId(),asset.load().units());
        cn.or15.cargoverse.trade.PlayerShippingStyleSavedData.get(level).discardPendingLeg(asset.ownerId(),asset.containerId());
        var empty=asset.withLoad(CargoLoad.EMPTY);
        CargoInstanceRepository.get(level).save(empty);
        CargoPhysicalRefreshService.scheduleAfterTransaction(level,empty);
        return empty;
    }
    private record Fingerprint(Object identity,int amount,int cost){}
    private static Fingerprint fingerprint(CargoContainerInstance a) {
        return new Fingerprint(a.load().content()==null?null:a.load().identity(),a.load().units(),a.load().acquisitionCost());
    }
    private static void send(ServerPlayer p,Session s,CargoContainerInstance asset,boolean open) {
        PacketDistributor.sendToPlayer(p,new CargoInspectionPacket(s.dimension,s.pos,s.token,s.hold.token(),open,
            asset==null?null:CargoInspectionProjection.create(p.serverLevel(),p,asset)));
    }
}
