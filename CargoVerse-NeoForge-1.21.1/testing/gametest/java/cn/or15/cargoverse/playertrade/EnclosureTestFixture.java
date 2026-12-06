package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.registry.ModBlocks;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

public final class EnclosureTestFixture {
    /** Exercise explicit terminal addresses and the real entrance route, never a core-rooted shortcut. */
    public static PlayerTradeInventory inventory(ServerLevel level,cn.or15.cargoverse.blockentity.EnclosureCoreBlockEntity enclosure) {
        var pos=enclosure.getBlockPos().offset(5,0,-3);
        if(level.getBlockEntity(pos) instanceof cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity existing)return existing.inventory();
        var block=ModBlocks.PLAYER_CONTAINER_LOADER.get();var state=block.defaultBlockState();
        level.setBlock(pos,state,Block.UPDATE_ALL);block.setPlacedBy(level,pos,state,null,net.minecraft.world.item.ItemStack.EMPTY);
        var terminal=(cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity)level.getBlockEntity(pos);
        if(!PlayerTradeLogisticsTestFixture.link(terminal,enclosure))throw new IllegalStateException("Could not connect enclosure entrance");
        return terminal.inventory();
    }
    public static List<BlockPos> fenceRectangle(ServerLevel level, BlockPos core, int width, int depth) {
        var facing=level.getBlockState(core).getValue(cn.or15.cargoverse.block.EnclosureCoreBlock.FACING);
        var positions=new LinkedHashSet<BlockPos>();
        for(int x=-2;x<=width;x++) {
            if(x < -1 || x > 1)positions.add(core.relative(facing.getClockWise(),x).relative(facing,-1));
            positions.add(core.relative(facing.getClockWise(),x).relative(facing,-(depth+1)));
        }
        for(int z=1;z<=depth+1;z++) {
            positions.add(core.relative(facing.getClockWise(),-2).relative(facing,-z));
            positions.add(core.relative(facing.getClockWise(),width).relative(facing,-z));
        }
        for(var pos:positions)level.setBlock(pos,ModBlocks.ENCLOSURE_FENCE.get().defaultBlockState(),Block.UPDATE_ALL);
        return List.copyOf(positions);
    }
    private EnclosureTestFixture() {}
}
