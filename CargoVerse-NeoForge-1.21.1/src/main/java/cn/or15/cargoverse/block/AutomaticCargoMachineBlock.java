package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.AutomaticCargoMachineBlockEntity;
import cn.or15.cargoverse.menu.AutomaticCargoUnloaderMenu;
import cn.or15.cargoverse.menu.AutomaticCargoLoaderMenu;
import cn.or15.cargoverse.playertrade.PlayerTradeLogisticsEndpoints;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.registry.ModItems;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;

public final class AutomaticCargoMachineBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty AUXILIARY = BooleanProperty.create("auxiliary");
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private final boolean loading;

    public AutomaticCargoMachineBlock(boolean loading) {
        super(Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion());
        this.loading = loading;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
            .setValue(AUXILIARY, false).setValue(POWERED, false));
    }

    public boolean isLoading() { return loading; }

    public BlockEntityType<AutomaticCargoMachineBlockEntity> blockEntityType() {
        return (loading ? ModBlockEntities.AUTOMATIC_CARGO_LOADER : ModBlockEntities.AUTOMATIC_CARGO_UNLOADER).get();
    }

    public static BlockPos controller(BlockPos pos, BlockState state) {
        return state.getValue(AUXILIARY) ? pos.relative(state.getValue(FACING).getClockWise()) : pos;
    }

    public static BlockPos cradle(BlockPos root, BlockState state) {
        return root.relative(state.getValue(FACING).getCounterClockWise());
    }

    public static boolean matchesPart(BlockState expected, BlockState actual) {
        return expected.is(actual.getBlock())
            && expected.setValue(POWERED, false) == actual.setValue(POWERED, false);
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(ignored -> new AutomaticCargoMachineBlock(loading)); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, AUXILIARY, POWERED); }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return rotate(state, mirror.getRotation(state.getValue(FACING))); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        var side = cradle(context.getClickedPos(), state);
        var level = context.getLevel();
        return level.getWorldBorder().isWithinBounds(side)
            && level.hasChunk(SectionPos.blockToSectionCoord(side.getX()), SectionPos.blockToSectionCoord(side.getZ()))
            && level.getBlockState(side).canBeReplaced(context) ? state : null;
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level instanceof ServerLevel server && !state.getValue(AUXILIARY)) {
            server.setBlock(cradle(pos, state), state.setValue(AUXILIARY, true).setValue(POWERED, false), UPDATE_ALL);
        }
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        var root = controller(pos, state);
        TerminalControllerLifecycle.removeTerminal(level, pos, state, replacement, AUXILIARY, false,
            List.of(false, true), auxiliary -> auxiliary ? cradle(root, state) : root,
            () -> {}, AutomaticCargoMachineBlock::matchesPart);
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(AUXILIARY) ? null : blockEntityType().create(pos, state);
    }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos neighbor, boolean moving) {
        var root = controller(pos, state);
        if (level instanceof ServerLevel server && PlayerTradeLogisticsEndpoints.loaded(server, root)
            && server.getBlockEntity(root) instanceof AutomaticCargoMachineBlockEntity machine) machine.updatePower(server);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                          BlockEntityType<T> type) {
        return createTickerHelper(type, blockEntityType(),
            (world, pos, placed, machine) -> machine.tick());
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(ModItems.LOGISTICS_TUNNEL_ENTRANCE.get())) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
        if (!(level.getBlockEntity(controller(pos, state)) instanceof AutomaticCargoMachineBlockEntity machine)
            || !machine.canConfigure(serverPlayer)) return InteractionResult.PASS;

        if (loading) {
            AutomaticCargoLoaderMenu.open(serverPlayer, machine, getName());
            return InteractionResult.CONSUME;
        }
        serverPlayer.openMenu(new SimpleMenuProvider((id, inventory, user) -> new AutomaticCargoUnloaderMenu(id, machine),
            state.getBlock().getName()), buffer -> {
                buffer.writeBlockPos(machine.getBlockPos());
                buffer.writeVarInt(AutomaticCargoUnloaderMenu.settingsOf(machine));
            });
        return InteractionResult.CONSUME;
    }

}
