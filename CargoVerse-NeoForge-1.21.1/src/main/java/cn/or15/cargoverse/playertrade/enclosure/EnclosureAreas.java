package cn.or15.cargoverse.playertrade.enclosure;

import cn.or15.cargoverse.block.EnclosureCoreBlock;
import cn.or15.cargoverse.block.EnclosureFenceBlock;
import cn.or15.cargoverse.config.CargoVerseConfig;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import cn.or15.cargoverse.playertrade.PlayerTradeLogisticsEndpoints;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;

/** Loaded-world topology cache, shared by cores on one boundary. No ticking fence entities. */
public final class EnclosureAreas {
    public static final int SEARCH_NODE_LIMIT = 4096;
    private static final Map<ServerLevel, Cache> CACHES = new WeakHashMap<>();
    public enum Status { READY, OPEN, TOO_LARGE, SEARCH_LIMIT, UNLOADED, MOVING, EMPTY }
    public record Result(Status status, EnclosureRegion region) {
        public boolean usable() { return status == Status.READY; }
    }
    private static final class Cache {
        final Map<BlockPos, Result> results = new HashMap<>();
        final Set<BlockPos> pending = new LinkedHashSet<>();
        final Set<ChunkPos> loadedChunks = new LinkedHashSet<>();
        Map<BlockPos,Integer> markings = Map.of();
        boolean markingsDirty;
        int perimeter, height;
    }

    public static void invalidate(ServerLevel level) {
        var cache = CACHES.get(level);
        if (cache != null) { cache.pending.addAll(cache.results.keySet());cache.results.clear();cache.markingsDirty=true; }
    }

    public static void chunkLoaded(ServerLevel level,ChunkPos pos) {
        CACHES.computeIfAbsent(level,ignored->new Cache()).loadedChunks.add(pos);
        invalidate(level);
    }
    public static void chunkUnloaded(ServerLevel level,ChunkPos pos) {
        var cache=CACHES.get(level);
        if(cache!=null)cache.loadedChunks.remove(pos);
        invalidate(level);
    }

    /** Server-tick-only world reads, after chunk FULL callbacks. Stable fences need no work. */
    public static void tick(ServerLevel level) {
        var cache=CACHES.get(level);if(cache==null)return;
        refreshLoadedChunks(level,cache);
        resolvePendingCores(level,cache);
        if(cache.markingsDirty&&cache.pending.isEmpty())updateMarkings(level,cache);
    }

    private static void refreshLoadedChunks(ServerLevel level,Cache cache) {
        int attempts=Math.min(8,cache.loadedChunks.size());
        for(int checked=0,processed=0;checked<attempts&&processed<2;checked++) {
            var pos=cache.loadedChunks.iterator().next();cache.loadedChunks.remove(pos);
            var chunk=level.getChunkSource().getChunkNow(pos.x,pos.z);
            // An unfinished FULL load must not starve ready chunks queued behind it.
            if(chunk==null) { cache.loadedChunks.add(pos);continue; }
            processed++;
            var sections=chunk.getSections();boolean reset=false;
            for(int index=0;index<sections.length;index++) {
                var section=sections[index];
                if(!section.maybeHas(state->state.getBlock() instanceof EnclosureFenceBlock))continue;
                int bottom=level.getMinBuildHeight()+index*16;
                for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++) {
                    var state=section.getBlockState(x,y,z);
                    if(state.getBlock() instanceof EnclosureFenceBlock) {
                        var at=new BlockPos(pos.getMinBlockX()+x,bottom+y,pos.getMinBlockZ()+z);
                        var refreshed=EnclosureFenceBlock.refreshConnections(level,at,state).setValue(EnclosureFenceBlock.MARKINGS,0);
                        if(refreshed!=state)level.setBlock(at,refreshed,Block.UPDATE_CLIENTS);
                        reset|=state.getValue(EnclosureFenceBlock.MARKINGS)!=0;
                    }
                }
            }
            // A reloaded chunk can carry stale saved markings. Force its current claims to be repainted.
            if(reset) {
                var retained=new HashMap<>(cache.markings);
                retained.keySet().removeIf(at->(at.getX()>>4)==pos.x&&(at.getZ()>>4)==pos.z);
                cache.markings=retained;cache.markingsDirty=true;
            }
        }
    }

    private static void resolvePendingCores(ServerLevel level,Cache cache) {
        for(int count=0;count<8&&!cache.pending.isEmpty();count++) {
            var core=cache.pending.iterator().next();cache.pending.remove(core);
            if(!PlayerTradeLogisticsEndpoints.loaded(level,core))continue;
            var state=level.getBlockState(core);
            if(state.getBlock() instanceof EnclosureCoreBlock&&state.getValue(EnclosureCoreBlock.PART)==EnclosureCoreBlock.Part.CONTROLLER)
                resolve(level,core);
            cache.pending.removeAll(cache.results.keySet());
            cache.markingsDirty=true;
        }
    }

    private static void updateMarkings(ServerLevel level,Cache cache) {
        var next=new HashMap<BlockPos,Integer>();var regions=new HashSet<EnclosureRegion>();
        for(var result:cache.results.values())if(result.usable()&&regions.add(result.region())) {
            var boundary=result.region().boundary();
            for(int index=0;index<boundary.size();index++) {
                var pos=boundary.get(index);
                if(!(level.getBlockState(pos).getBlock() instanceof EnclosureFenceBlock))continue;
                var before=boundary.get((index+boundary.size()-1)%boundary.size());
                var after=boundary.get((index+1)%boundary.size());int mask=0;
                for(var direction:Direction.Plane.HORIZONTAL)
                    if(pos.relative(direction).equals(before)||pos.relative(direction).equals(after))mask|=EnclosureFenceBlock.markingBit(direction);
                next.merge(pos,mask,(a,b)->a|b);
            }
        }
        var changed=new HashSet<>(cache.markings.keySet());changed.addAll(next.keySet());
        for(var pos:changed) {
            int mask=next.getOrDefault(pos,0);
            if(cache.markings.getOrDefault(pos,0)==mask||!PlayerTradeLogisticsEndpoints.loaded(level,pos))continue;
            var state=level.getBlockState(pos);
            if(state.getBlock() instanceof EnclosureFenceBlock) {
                var refreshed=EnclosureFenceBlock.refreshConnections(level,pos,state).setValue(EnclosureFenceBlock.MARKINGS,mask);
                if(refreshed!=state)level.setBlock(pos,refreshed,Block.UPDATE_CLIENTS);
            }
        }
        cache.markings=next;cache.markingsDirty=false;
    }

    public static Result resolve(ServerLevel level, BlockPos core) {
        var cache = CACHES.computeIfAbsent(level, ignored -> new Cache());
        int perimeter = CargoVerseConfig.enclosureMaxPerimeter.get(), height = CargoVerseConfig.enclosureHeight.get();
        if (cache.perimeter != perimeter || cache.height != height) {
            invalidate(level);cache.perimeter = perimeter; cache.height = height;
        }
        var existing = cache.results.get(core);
        if (existing != null) return existing;
        var result = discover(level, core, perimeter, height);
        // Only successful regions are shared. A core elsewhere in the connected graph
        // may belong to a separate ring behind a bridge or articulation point.
        if (result.usable()) for (var pos : result.region.boundary()) {
            var state=level.getBlockState(pos);
            if(state.getBlock() instanceof EnclosureCoreBlock) cache.results.put(EnclosureCoreBlock.controllerPosition(pos,state),result);
        }
        cache.results.put(core.immutable(), result);
        cache.markingsDirty=true;
        return result;
    }

    private static Result discover(ServerLevel level, BlockPos core, int perimeter, int height) {
        if (!PlayerTradeLogisticsEndpoints.loaded(level, core)) return failure(Status.UNLOADED);
        if (!PlayerTradeFacilityAccess.isStatic(level, core)) return failure(Status.MOVING);
        var state=level.getBlockState(core);
        if (!EnclosureCoreBlock.isComplete(level,core,state)) return failure(Status.OPEN);
        var start=EnclosureCoreBlock.boundaryAnchor(core,state.getValue(EnclosureCoreBlock.FACING));
        var graph=new HashMap<BlockPos,Set<BlockPos>>();var pending=new ArrayDeque<BlockPos>();
        var validated=new HashSet<BlockPos>();
        graph.put(start,new HashSet<>());pending.add(start);
        while(!pending.isEmpty()) {
            var pos=pending.removeFirst();var current=level.getBlockState(pos);
            for(var direction:Direction.Plane.HORIZONTAL) {
                if(current.getBlock() instanceof EnclosureCoreBlock && (!current.getValue(EnclosureCoreBlock.PART).boundaryMember()
                    || direction.getAxis()!=current.getValue(EnclosureCoreBlock.FACING).getClockWise().getAxis()))continue;
                var next=pos.relative(direction);
                if(!PlayerTradeLogisticsEndpoints.loaded(level,next))return failure(Status.UNLOADED);
                var other=level.getBlockState(next);
                boolean nextCore=other.getBlock() instanceof EnclosureCoreBlock;
                boolean currentCore=current.getBlock() instanceof EnclosureCoreBlock;
                if(!(other.getBlock() instanceof EnclosureFenceBlock)&&!nextCore)continue;
                if(nextCore) {
                    if(!other.getValue(EnclosureCoreBlock.PART).boundaryMember())continue;
                    var root=EnclosureCoreBlock.controllerPosition(next,other);
                    if(!currentCore || !root.equals(EnclosureCoreBlock.controllerPosition(pos,current))) {
                        if(!EnclosureCoreBlock.fenceSocket(other,direction.getOpposite())
                            || currentCore&&!EnclosureCoreBlock.fenceSocket(current,direction))continue;
                    }
                    if(validated.add(root)&&!EnclosureCoreBlock.isComplete(level,root,level.getBlockState(root)))return failure(Status.OPEN);
                } else if(currentCore&&!EnclosureCoreBlock.fenceSocket(current,direction))continue;
                if(!PlayerTradeFacilityAccess.isStatic(level,next))return failure(Status.MOVING);
                if(!graph.containsKey(next)) {
                    if(graph.size()>=SEARCH_NODE_LIMIT)return failure(Status.SEARCH_LIMIT);
                    graph.put(next,new HashSet<>());pending.add(next);
                }
                graph.get(pos).add(next);graph.get(next).add(pos);
            }
        }
        var boundary=EnclosureTopology.outerBoundary(graph,start);
        if(boundary.isEmpty())return failure(Status.OPEN);
        if(boundary.size()>perimeter)return failure(Status.TOO_LARGE);
        var region=new EnclosureRegion(boundary,height);
        return region.columnCount()==0?failure(Status.EMPTY):new Result(Status.READY,region);
    }

    private static Result failure(Status status) { return new Result(status, null); }
    private EnclosureAreas() {}
}
