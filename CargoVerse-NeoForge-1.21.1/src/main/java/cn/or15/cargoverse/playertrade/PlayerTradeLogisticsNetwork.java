package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock;
import cn.or15.cargoverse.blockentity.LogisticsTunnelEntranceBlockEntity;
import cn.or15.cargoverse.config.CargoVerseConfig;
import cn.or15.cargoverse.network.TunnelDeliveryPacket;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.network.PacketDistributor;

/** Bounded device-rooted physical reachability. Contains no station IDs, claims or binding authority. */
public final class PlayerTradeLogisticsNetwork extends SavedData {
    public static final int MAX_NODES=4096, MAX_ENDPOINTS=128;
    private static final int MAX_DELIVERIES_PER_TICK = 32;
    private final Map<BlockPos,Route> routes=new LinkedHashMap<>();
    private final Map<BlockPos,Set<BlockPos>> interests=new HashMap<>();
    private final Map<BlockPos,Integer> lights=new HashMap<>();
    private final Set<BlockPos> visual=new LinkedHashSet<>();
    private final ArrayDeque<BlockPos> queue=new ArrayDeque<>();
    private final Set<ChunkPos> loadedChunks=new LinkedHashSet<>();
    private final Set<Delivery> sentDeliveries = new HashSet<>();
    private long deliveryTick = Long.MIN_VALUE;
    private long changes,merged,started,completed,visited,discarded,failed,nanos;
    public static PlayerTradeLogisticsNetwork get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(PlayerTradeLogisticsNetwork::new,(tag,registries)->new PlayerTradeLogisticsNetwork()),"cargoverse_device_logistics");
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries) {return tag;}
    public List<BlockPos> reachable(ServerLevel level,BlockPos origin) {
        if(!PlayerTradeLogisticsEndpoints.loaded(level,origin)||!PlayerTradeFacilityAccess.isStatic(level,origin))return List.of();
        var route=routes.get(origin);
        int range=CargoVerseConfig.playerTradeLogisticsRange.get();
        if(route!=null && route.range!=range) {invalidate(origin);route=null;}
        if(route==null) {
            route=new Route(origin.immutable(),range,level.getGameTime());routes.put(route.origin,route);
            var state=level.getBlockState(origin);
            // Watch even empty mounting positions so installing/removing an adapter invalidates this view.
            for(var member:PlayerTradeLogisticsEndpoints.members(origin,state)) {
                watch(route,member);if(!PlayerTradeLogisticsEndpoints.loaded(level,member))continue;
                for(var d:Direction.Plane.HORIZONTAL)if(PlayerTradeLogisticsEndpoints.mountsEntrance(level.getBlockState(member),d))watch(route,member.relative(d));
            }
            var entrances=level.getBlockEntity(origin) instanceof LogisticsTunnelEntranceBlockEntity entrance?List.of(entrance):TunnelNetworks.terminalEntrances(level,origin);
            for(var entrance:entrances) {
                route.frequencies.add(entrance.networkId());watch(route,entrance.getBlockPos());
                var direction=entrance.getBlockState().getValue(cn.or15.cargoverse.block.LogisticsTunnelEntranceBlock.FACING);
                var pos=entrance.getBlockPos().relative(direction);watch(route,pos);
                var shape=PlayerTradeTunnelConnections.effective(level,pos);
                if(shape!=null&&shape.planarPort(direction.getOpposite()))
                    route.frontier.add(new Node(pos,1,new Node(entrance.getBlockPos(),0,null)));
            }
            queue.add(route.origin);started++;
        }
        route.used=level.getGameTime();
        return route.done&&!route.invalid?route.endpoints:List.of();
    }
    /** Use a ready route directly. A pending route can spend the server's remaining work budget. */
    List<BlockPos> reachableForTransfer(ServerLevel level, BlockPos origin) {
        var endpoints = reachable(level, origin);
        var route = routes.get(origin);
        if (route == null || route.done) return endpoints;
        tick(level);
        return reachable(level, origin);
    }

    /** Reconstruct only the endpoint used by a committed transfer, from the same search. */
    List<BlockPos> transferPath(BlockPos origin, BlockPos storageEntrance) {
        var route = routes.get(origin);
        if (route == null || !route.done || route.invalid) return List.of();
        var node = route.found.get(storageEntrance);
        if (node == null) return List.of();
        var path = new ArrayList<BlockPos>(node.distance + 2);
        path.add(storageEntrance);
        for (; node != null; node = node.parent) path.add(node.pos);
        return List.copyOf(path.reversed());
    }

    void animateDelivery(ServerLevel level, BlockPos origin, BlockPos storageEntrance, boolean insert) {
        if (level.players().isEmpty()) return;
        long now = level.getGameTime();
        if (now != deliveryTick) {
            deliveryTick = now;
            sentDeliveries.clear();
        }
        if (sentDeliveries.size() >= MAX_DELIVERIES_PER_TICK) return;
        var path = transferPath(origin, storageEntrance);
        if (path.isEmpty()) return;
        if (!insert) path = path.reversed();
        var delivery = new Delivery(path.getFirst(), path.getLast());
        if (sentDeliveries.contains(delivery)) return;

        var viewers = new HashSet<ServerPlayer>();
        var chunks = new HashSet<ChunkPos>();
        for (var pos : path) {
            var chunk = new ChunkPos(pos);
            if (chunks.add(chunk)) viewers.addAll(level.getChunkSource().chunkMap.getPlayers(chunk, false));
        }
        if (viewers.isEmpty()) return;
        var packet = new TunnelDeliveryPacket(level.dimension().location(), now, path);
        sentDeliveries.add(delivery);
        for (var viewer : viewers) PacketDistributor.sendToPlayer(viewer, packet);
    }

    private void watch(Route r,BlockPos pos) {
        pos=pos.immutable();if(r.observed.add(pos))interests.computeIfAbsent(pos,k->new HashSet<>()).add(r.origin);
    }
    private void invalidate(BlockPos root) {
        var r=routes.remove(root);if(r==null)return;
        if(!r.done)discarded++;
        for(var p:r.observed) {var set=interests.get(p);if(set!=null){set.remove(root);if(set.isEmpty())interests.remove(p);}}
        for(var p:r.nodes) {lights.computeIfPresent(p,(k,n)->n<=1?null:n-1);visual.add(p);}
        queue.remove(root);
    }
    public void changed(ServerLevel level,BlockPos pos) {
        changes++;var affected=new HashSet<BlockPos>();
        for(var p:PlayerTradeTunnelConnections.affected(pos))affected.addAll(interests.getOrDefault(p,Set.of()));
        if(affected.isEmpty())merged++;
        affected.forEach(this::invalidate);
    }
    public void refreshVisual(BlockPos pos) {visual.add(pos.immutable());}
    /** Chunk load callbacks must not read world neighbors until the FULL future has completed. */
    public void chunkLoaded(ServerLevel level,ChunkPos chunk) {
        chunkChanged(level,chunk);
        loadedChunks.add(chunk);
    }
    public void chunkUnloaded(ServerLevel level,ChunkPos chunk) {
        loadedChunks.remove(chunk);
        chunkChanged(level,chunk);
    }
    public void chunkChanged(ServerLevel level,ChunkPos chunk) {
        var affected=new HashSet<BlockPos>();
        interests.forEach((p,set)->{if((p.getX()>>4)==chunk.x&&(p.getZ()>>4)==chunk.z)affected.addAll(set);});
        affected.forEach(this::invalidate);
    }
    public static void tickAll(MinecraftServer server) {
        var levels=new ArrayList<ServerLevel>();server.getAllLevels().forEach(levels::add);
        if(levels.isEmpty())return;
        int start=Math.floorMod(server.getTickCount(),levels.size());
        for(int i=0;i<levels.size();i++) {var level=levels.get((start+i)%levels.size());get(level).tick(level);}
    }
    public void tick(ServerLevel level) {
        var budget=PlayerTradeLogisticsBudget.get(level.getServer());long begin=System.nanoTime();
        // Only a normal server tick may run these world reads. Server.execute() alone is
        // insufficient: the chunk loader also drains that executor while waiting for FULL.
        for(int count=0;count<8&&!loadedChunks.isEmpty()&&budget.take();count++) {
            var pos=loadedChunks.iterator().next();loadedChunks.remove(pos);
            var chunk=level.getChunkSource().getChunkNow(pos.x,pos.z);
            if(chunk!=null)PlayerTradeLogisticsTunnelBlock.refreshLoadedChunk(level,chunk);
            else loadedChunks.add(pos);
        }
        while(!queue.isEmpty()&&budget.remaining()>0) {
            var root=queue.removeFirst();var r=routes.get(root);if(r==null||r.done)continue;
            for(int slice=0;slice<64&&!r.frontier.isEmpty()&&budget.take();slice++) {
                visited++;var node=r.frontier.removeFirst();watch(r,node.pos);
                if(node.distance>r.range||!PlayerTradeLogisticsEndpoints.loaded(level,node.pos)||!r.seen.add(node.pos))continue;
                if(r.seen.size()>MAX_NODES){r.invalid=true;r.frontier.clear();break;}
                var shape=PlayerTradeTunnelConnections.effective(level,node.pos);if(shape==null)continue;
                r.pendingNodes.add(node.pos);
                for(var next:PlayerTradeTunnelConnections.candidates(node.pos,shape)) {
                    watch(r,next);if(!PlayerTradeLogisticsEndpoints.loaded(level,next))continue;
                    var other=PlayerTradeTunnelConnections.effective(level,next);
                    if(other!=null) {
                        if(node.distance<r.range && PlayerTradeTunnelConnections.linked(node.pos,shape,next,other))r.frontier.add(new Node(next,node.distance+1,node));
                    } else {
                        var delta=next.subtract(node.pos);
                        if(delta.getY()!=0||Math.abs(delta.getX())+Math.abs(delta.getZ())!=1)continue;
                        var outward=Direction.getNearest(-delta.getX(),0,-delta.getZ());
                        if(!shape.planarPort(outward.getOpposite())||!PlayerTradeLogisticsEndpoints.connects(level.getBlockState(next),outward))continue;
                        var target=PlayerTradeLogisticsEndpoints.resolve(level,next);
                        if(target instanceof LogisticsTunnelEntranceBlockEntity entrance&&r.frequencies.contains(entrance.networkId()))
                            r.found.putIfAbsent(target.getBlockPos(),node);
                        if(r.found.size()>MAX_ENDPOINTS){r.invalid=true;r.frontier.clear();break;}
                    }
                }
            }
            if(r.frontier.isEmpty()) {
                r.done=true;completed++;if(r.invalid)failed++;
                else {r.endpoints=List.copyOf(r.found.keySet());r.nodes=Set.copyOf(r.pendingNodes);for(var p:r.nodes){lights.merge(p,1,Integer::sum);visual.add(p);}}
            } else queue.addLast(root);
        }
        while(!visual.isEmpty()&&budget.take()) {
            var p=visual.iterator().next();visual.remove(p);if(!PlayerTradeLogisticsEndpoints.loaded(level,p))continue;
            var state=level.getBlockState(p);if(state.getBlock() instanceof PlayerTradeLogisticsTunnelBlock && state.getValue(PlayerTradeLogisticsTunnelBlock.ACTIVE)!=lights.containsKey(p))
                level.setBlock(p,state.setValue(PlayerTradeLogisticsTunnelBlock.ACTIVE,lights.containsKey(p)),Block.UPDATE_CLIENTS);
        }
        if(level.getGameTime()%200==0)for(var r:List.copyOf(routes.values()))if(level.getGameTime()-r.used>1200)invalidate(r.origin);
        long elapsed=System.nanoTime()-begin;nanos+=elapsed;budget.recordTime(elapsed);
    }
    public String diagnostics(ServerLevel level) {
        var budget=PlayerTradeLogisticsBudget.get(level.getServer());
        return "routes="+routes.size()+" loading="+loadedChunks.size()+" checking="+queue.size()+" events="+changes+" merged="+merged+" rebuilds="+completed+"/"+started+" stale="+discarded+" failed="+failed+" visited="+visited+" workMs="+String.format(Locale.ROOT,"%.3f",nanos/1_000_000d)+" tickWork="+budget.used()+"/"+budget.limit();
    }
    private record Node(BlockPos pos,int distance,Node parent) {}
    private record Delivery(BlockPos from, BlockPos to) {}
    private static final class Route {
        final BlockPos origin;final int range;long used;boolean done,invalid;
        final Set<UUID> frequencies=new HashSet<>();
        final ArrayDeque<Node> frontier=new ArrayDeque<>();
        final Set<BlockPos> seen=new HashSet<>(),observed=new HashSet<>(),pendingNodes=new HashSet<>();
        final Map<BlockPos,Node> found=new LinkedHashMap<>();
        List<BlockPos> endpoints=List.of();Set<BlockPos> nodes=Set.of();
        Route(BlockPos origin,int range,long used){this.origin=origin;this.range=range;this.used=used;}
    }
}
