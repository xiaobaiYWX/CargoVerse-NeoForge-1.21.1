package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.PortableTankBlockEntity;
import cn.or15.cargoverse.fluid.PortableTankItemFluidHandler;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModItems;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

/** Placeable form of the carried portable tank. */
public final class PortableTankBlock extends BaseEntityBlock {
    private static final VoxelShape BASE =
        box(0.0D, 0.0D, 3.0D, 16.0D, 2.0D, 13.0D);
    private static final VoxelShape LEFT_FRAME =
        box(0.0D, 2.0D, 3.0D, 2.0D, 11.0D, 13.0D);
    private static final VoxelShape RIGHT_FRAME =
        box(14.0D, 2.0D, 3.0D, 16.0D, 11.0D, 13.0D);
    private static final VoxelShape TANK_BODY =
        box(2.0D, 2.0D, 4.0D, 14.0D, 10.0D, 12.0D);
    private static final VoxelShape SHAPE = Shapes.or(
        BASE, LEFT_FRAME, RIGHT_FRAME, TANK_BODY
    ).optimize();

    public PortableTankBlock() {
        super(Properties.ofFullCopy(Blocks.WHITE_STAINED_GLASS)
            .strength(0.8F).noOcclusion());
    }

    @Override
    protected MapCodec<? extends PortableTankBlock> codec() {
        return simpleCodec(properties -> new PortableTankBlock());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level,
                                  BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level,
                                           BlockPos pos,
                                           CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state,
                                               Level level, BlockPos pos,
                                               Player player,
                                               InteractionHand hand,
                                               BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof PortableTankBlockEntity tank)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        boolean transferred = FluidUtil.interactWithFluidHandler(player, hand,
            tank.tank());
        return transferred ? ItemInteractionResult.sidedSuccess(level.isClientSide)
            : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof PortableTankBlockEntity tank) {
            tank.setFluid(new PortableTankItemFluidHandler(stack).getFluid());
        }
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state,
                                       LootParams.Builder params) {
        ItemStack result = new ItemStack(ModItems.PORTABLE_TANK.get());
        BlockEntity blockEntity = params.getOptionalParameter(
            LootContextParams.BLOCK_ENTITY);
        if (blockEntity instanceof PortableTankBlockEntity tank) {
            new PortableTankItemFluidHandler(result).fill(tank.tank().getFluid(),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        }
        return List.of(result);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return ModBlockEntities.PORTABLE_TANK.get().create(pos, state);
    }
}
