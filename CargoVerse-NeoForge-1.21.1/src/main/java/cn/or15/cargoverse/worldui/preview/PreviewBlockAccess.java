package cn.or15.cargoverse.worldui.preview;

import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/** Neighbors come from the preview, never from the world around the projector. */
public final class PreviewBlockAccess implements BlockGetter {
    private final Long2ObjectOpenHashMap<BlockState> states = new Long2ObjectOpenHashMap<>();
    private final int height;

    public PreviewBlockAccess(int height) { this.height = height; }

    public void add(CargoStructurePreviewSnapshot.PreviewBlock block) {
        states.put(BlockPos.asLong(block.x(), block.y(), block.z()), Block.stateById(block.stateId()));
    }

    public boolean visible(BlockState state, BlockPos pos, Direction face) {
        return Block.shouldRenderFace(state, this, pos, face, pos.relative(face));
    }

    @Override public BlockState getBlockState(BlockPos pos) {
        if (pos.getY() < 0 || pos.getY() >= height) return Blocks.AIR.defaultBlockState();
        BlockState state = states.get(pos.asLong());
        return state == null ? Blocks.AIR.defaultBlockState() : state;
    }
    @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
    @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
    @Override public int getHeight() { return height; }
    @Override public int getMinBuildHeight() { return 0; }
}
