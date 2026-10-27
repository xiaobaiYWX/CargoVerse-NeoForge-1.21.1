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
    private static final Map<ServerPlayer,Session> SESSIONS=new WeakHashMap<>();
    private static final Map<ServerPlayer,CargoInspectionQueryGate> QUERIES=new WeakHashMap<>();
    private CargoInspectionService(){}
    private static final class Session {
        final UUID token=UUID.randomUUID(); final BlockPos pos; final ResourceLocation dimension; final long id;
        final CargoInspectionHold hold=new CargoInspectionHold(); long touched=System.nanoTime();long refreshed;
        Session(ServerPlayer p,BlockPos pos,long id){this.pos=pos.immutable();this.id=id;dimension=p.level().dimension().location();}
    }
    public static CargoContainerInstance accessible(ServerPlayer p,BlockPos pos) {
        if(p==null||p.isSpectator()||!CargoInfoAccess.isHoldingPda(p)||!ServerPacketValidation.loaded(p,pos)
            ||p.position().distanceToSqr(TradeMapWorldPosition.project(p.level(),Vec3.atCenterOf(pos)))>64)return null;
        // The use-block event already provides its validated target. A second server-side ray
        // can lag behind the client's aim or use a different physical-structure coordinate space.
        // Read-only HUD requests use the same loaded/range/asset checks, not a second ray.
        var asset=CargoInstanceRepository.get(p.serverLevel()).peekAt(pos);
        return asset==null||asset.physical()==null
            ||CargoInstanceRepository.get(p.serverLevel()).isRemovalPending(asset.containerId())?null:asset;
    }
    public static void preview(ServerPlayer p,BlockPos pos) {
        if(!QUERIES.computeIfAbsent(p,ignored->new CargoInspectionQueryGate()).acquire(p.serverLevel().getGameTime()))return;
        var asset=accessible(p,pos);
        CargoInspectionView view=asset==null?null:summary(p,asset);
        PacketDistributor.sendToPlayer(p,new CargoInspectionPacket(p.level().dimension().location(),pos,
            CargoInspectionPacket.NONE,CargoInspectionPacket.NONE,false,view));
    }
    private static CargoInspectionView summary(ServerPlayer p,CargoContainerInstance a) {
        return new CargoInspectionView(a.containerId(),a.displayName(),"",a.load().goodId(),
            a.load().content()==null?"0":cn.or15.cargoverse.cargo.content.CargoSelectors.quantity(a.load().goodId(),a.load().units()),
            CargoOwnerNameResolver.resolve(p.serverLevel(),a.ownerId().toString()),"","",0,false,List.of(),List.of());
    }
    public static boolean open(ServerPlayer p,BlockPos pos) {
        var asset=accessible(p,pos);if(asset==null)return false;
        var session=new Session(p,pos,asset.containerId());SESSIONS.put(p,session);send(p,session,asset,true);return true;
    }
    public static void action(ServerPlayer p,CargoInspectionActionPacket packet) {
        var s=SESSIONS.get(p);if(s==null||!s.token.equals(packet.session()))return;
        if(packet.action()==CargoInspectionActionPacket.Action.CLOSE){SESSIONS.remove(p);return;}
        long now=System.nanoTime();
        var asset=s.dimension.equals(p.level().dimension().location())&&now>=s.touched&&now-s.touched<=30_000_000_000L
            ?accessible(p,s.pos):null;
        if(asset==null||asset.containerId()!=s.id){SESSIONS.remove(p);send(p,s,null,false);return;}
        s.touched=now;
        switch(packet.action()) {
            case REFRESH -> {if(now-s.refreshed<500_000_000L)return;s.refreshed=now;}
            case CANCEL_CLEAR -> s.hold.cancel();
            case BEGIN_CLEAR -> {if(clearable(p,asset))s.hold.begin(now,fingerprint(asset));}
            case CONFIRM_CLEAR -> {
                asset=CargoInstanceRepository.get(p.serverLevel()).findById(s.id);
                if(asset==null){SESSIONS.remove(p);send(p,s,null,false);return;}
                boolean valid=s.hold.consume(packet.hold(),now,fingerprint(asset));
                if(valid&&clearable(p,asset)) {
                    // Delete only the load. No payment, delivery reward or container dismantling.
                    var stats=cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData.get(p.serverLevel());
                    stats.recordCargoLoss(asset.ownerId(),asset.load().units());
                    cn.or15.cargoverse.trade.PlayerShippingStyleSavedData.get(p.serverLevel())
                        .discardPendingLeg(asset.ownerId(),asset.containerId());
                    asset=asset.withLoad(CargoLoad.EMPTY);
                    CargoInstanceRepository.get(p.serverLevel()).save(asset);
                    CargoPhysicalRefreshService.scheduleAfterTransaction(p.serverLevel(),asset);
                }
            }
            default -> { }
        }
        send(p,s,asset,false);
    }
    private static boolean clearable(ServerPlayer p,CargoContainerInstance asset) {
        return clearable(p.getUUID(),asset);
    }
    static boolean clearable(UUID player,CargoContainerInstance asset) {
        return asset!=null&&asset.isActive()&&asset.ownerId().equals(player)&&asset.hasCargo()&&!asset.load().isQuarantined();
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
