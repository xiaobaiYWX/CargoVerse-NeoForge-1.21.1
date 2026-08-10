package cn.or15.cargoverse.block;

import cn.or15.cargoverse.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** A placeable currency pile containing between one and eight Enderite Blocks. */
public final class EnderiteBlock extends Block {
    public static final IntegerProperty AMOUNT = IntegerProperty.create("amount", 1, 8);
    private static final VoxelShape LOW_SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 8.0D, 16.0D);
    private static final VoxelShape FULL_SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D);

    public EnderiteBlock() {
        super(Properties.of().strength(0.5F).sound(SoundType.AMETHYST).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(AMOUNT, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AMOUNT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState existing = context.getLevel().getBlockState(context.getClickedPos());
        if (existing.is(this)) {
            return existing.setValue(AMOUNT, Math.min(8, existing.getValue(AMOUNT) + 1));
        }
        return defaultBlockState();
    }

    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return context.getItemInHand().is(ModItems.ENDERITE_BLOCK.get()) && state.getValue(AMOUNT) < 8;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AMOUNT) >= 5 ? FULL_SHAPE : LOW_SHAPE;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(ModItems.ENDERITE_BLOCK.get(), state.getValue(AMOUNT)));
    }
}
