package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.TradeMapTableBlock;
import cn.or15.cargoverse.block.TradeMapTableOrientation;
import cn.or15.cargoverse.block.TradeMapTableStructure;
import cn.or15.cargoverse.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/** Render anchor for a chart table; all map data remains in the client-local map store. */
public final class TradeMapTableBlockEntity extends BlockEntity {
    private static final int FAILED_RESOLVE_RETRY_TICKS = 20;

    private TradeMapTableStructure cachedStructure;
    private long nextResolveGameTime;

    public TradeMapTableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRADE_MAP_TABLE.get(), pos, state);
    }

    /** Resolves a complete component once, then shares the result with every member. */
    public Optional<TradeMapTableStructure> resolveStructure() {
        if (this.cachedStructure != null) {
            if (this.worldPosition.equals(this.cachedStructure.controller())
                && this.level != null
                && !this.cachedStructure.isStillComplete(this.level)) {
                clearCachedMembers(this.level, this.cachedStructure,
                    this.level.getGameTime() + FAILED_RESOLVE_RETRY_TICKS);
                return Optional.empty();
            }
            return Optional.of(this.cachedStructure);
        }
        if (this.level == null || this.level.getGameTime() < this.nextResolveGameTime) {
            return Optional.empty();
        }
        Optional<TradeMapTableStructure> resolved = TradeMapTableStructure.resolve(
            this.level, this.worldPosition);
        if (resolved.isEmpty()) {
            this.nextResolveGameTime = this.level.getGameTime()
                + FAILED_RESOLVE_RETRY_TICKS;
            return Optional.empty();
        }
        cacheForMembers(this.level, resolved.get());
        return resolved;
    }

    public void invalidateStructureCache() {
        this.cachedStructure = null;
        this.nextResolveGameTime = 0L;
    }

    /** Invalidates every possible same-plane member after a table block changes. */
    public static void invalidateNearby(Level level, BlockPos changedPos,
                                        BlockState tableState) {
        if (!(tableState.getBlock() instanceof TradeMapTableBlock)
            || !tableState.hasProperty(TradeMapTableBlock.FACING)) return;
        Direction facing = tableState.getValue(TradeMapTableBlock.FACING);
        Direction right = TradeMapTableOrientation.right(facing);
        Direction down = TradeMapTableOrientation.down(facing);
        int radius = TradeMapTableStructure.MAX_SIZE - 1;
        for (int v = -radius; v <= radius; v++) {
            for (int u = -radius; u <= radius; u++) {
                BlockPos candidate = changedPos.relative(right, u).relative(down, v);
                if (level.getBlockEntity(candidate)
                    instanceof TradeMapTableBlockEntity table) {
                    table.invalidateStructureCache();
                }
            }
        }
    }

    private static void cacheForMembers(Level level,
                                        TradeMapTableStructure structure) {
        for (int v = 0; v < structure.size(); v++) {
            for (int u = 0; u < structure.size(); u++) {
                BlockPos member = structure.controller()
                    .relative(structure.right(), u)
                    .relative(structure.down(), v);
                if (level.getBlockEntity(member)
                    instanceof TradeMapTableBlockEntity table) {
                    table.cachedStructure = structure;
                    table.nextResolveGameTime = 0L;
                }
            }
        }
    }

    private static void clearCachedMembers(Level level,
                                           TradeMapTableStructure structure,
                                           long nextResolveGameTime) {
        for (int v = 0; v < structure.size(); v++) {
            for (int u = 0; u < structure.size(); u++) {
                BlockPos member = structure.controller()
                    .relative(structure.right(), u)
                    .relative(structure.down(), v);
                if (level.getBlockEntity(member)
                    instanceof TradeMapTableBlockEntity table) {
                    table.cachedStructure = null;
                    table.nextResolveGameTime = nextResolveGameTime;
                }
            }
        }
    }
}
