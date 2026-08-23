package cn.or15.cargoverse.block;

import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.blockentity.NavigationMarkBlockEntity;
import cn.or15.cargoverse.network.OpenNavigationMarkScreenPacket;
import cn.or15.cargoverse.trademap.marker.TradeMapNavigationMarkSync;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** A fixed-north, three-block-tall navigation beacon anchored by its lowest block. */
public final class NavigationMarkBlock extends BaseEntityBlock {
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    private static final VoxelShape MAIN_SHAPE = Shapes.block();
    private static final VoxelShape MIDDLE_SHAPE = Block.box(6.0D, 0.0D, 6.0D, 10.0D, 16.0D, 10.0D);
    private static final VoxelShape UPPER_SHAPE = Shapes.or(
        Block.box(6.0D, 0.0D, 6.0D, 10.0D, 9.0D, 10.0D),
        Block.box(1.0D, 2.0D, 1.0D, 15.0D, 16.0D, 15.0D)
    );

    public NavigationMarkBlock() {
        super(Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0F, 6.0F)
            .sound(SoundType.COPPER)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK));
        registerDefaultState(stateDefinition.any().setValue(PART, Part.MAIN));
    }

    @Override
    protected MapCodec<? extends NavigationMarkBlock> codec() {
        return simpleCodec(properties -> new NavigationMarkBlock());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos mainPos = context.getClickedPos();
        return canReplace(context, mainPos.above()) && canReplace(context, mainPos.above(2))
            ? defaultBlockState()
            : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || state.getValue(PART) != Part.MAIN) return;
        if (placer != null
            && level.getBlockEntity(pos) instanceof NavigationMarkBlockEntity beacon) {
            beacon.updateNavigationSettings(beacon.navigationName(),
                beacon.sharedNavigation(), placer.getUUID());
        }
        level.setBlock(pos.above(), state.setValue(PART, Part.MIDDLE), Block.UPDATE_ALL);
        level.setBlock(pos.above(2), state.setValue(PART, Part.UPPER), Block.UPDATE_ALL);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        Part part = state.getValue(PART);
        if (direction == part.requiredNeighborDirection()
            && !isPart(neighborState, part.requiredNeighborPart())) {
            return Blocks.AIR.defaultBlockState();
        }
        if (part == Part.MIDDLE && direction == Direction.UP && !isPart(neighborState, Part.UPPER)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
                                              BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hitResult) {
        return openNameScreen(state, level, pos, player)
            ? ItemInteractionResult.sidedSuccess(level.isClientSide)
            : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hitResult) {
        return openNameScreen(state, level, pos, player)
            ? InteractionResult.sidedSuccess(level.isClientSide)
            : InteractionResult.PASS;
    }

    private static boolean openNameScreen(BlockState state, Level level, BlockPos pos,
                                          Player player) {
        if (level.isClientSide) return true;
        BlockPos mainPos = mainPosition(pos, state);
        if (!(player instanceof ServerPlayer serverPlayer)
            || !(level.getBlockEntity(mainPos) instanceof NavigationMarkBlockEntity beacon)) {
            return false;
        }
        beacon.updateNavigationSettings(beacon.navigationName(),
            beacon.sharedNavigation(), serverPlayer.getUUID());
        boolean editable = beacon.mayEdit(serverPlayer.getUUID())
            || serverPlayer.hasPermissions(2);
        if (!beacon.navigationName().isBlank() && level instanceof ServerLevel serverLevel) {
            TradeMapNavigationMarkSync.register(serverLevel, beacon);
        }
        PacketDistributor.sendToPlayer(serverPlayer,
            new OpenNavigationMarkScreenPacket(mainPos, beacon.navigationName(),
                beacon.sharedNavigation(), editable));
        return true;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos,
                                        BlockState state, Player player) {
        if (!level.isClientSide && state.getValue(PART) != Part.MAIN) {
            BlockPos mainPos = mainPosition(pos, state);
            BlockState mainState = level.getBlockState(mainPos);
            if (isPart(mainState, Part.MAIN)) {
                level.destroyBlock(mainPos, !player.isCreative(), player);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos,
                            BlockState newState, boolean movedByPiston) {
        if (state.getValue(PART) == Part.MAIN && !state.is(newState.getBlock())
            && level instanceof ServerLevel serverLevel) {
            TradeMapNavigationMarkSync.remove(serverLevel, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                  CollisionContext context) {
        return switch (state.getValue(PART)) {
            case MAIN -> MAIN_SHAPE;
            case MIDDLE -> MIDDLE_SHAPE;
            case UPPER -> UPPER_SHAPE;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN
            ? ModBlockEntities.NAVIGATION_MARK.get().create(pos, state)
            : null;
    }

    public static BlockPos mainPosition(BlockPos pos, BlockState state) {
        return pos.below(state.getValue(PART).offset());
    }

    private static boolean canReplace(BlockPlaceContext context, BlockPos pos) {
        Level level = context.getLevel();
        return !level.isOutsideBuildHeight(pos)
            && level.getWorldBorder().isWithinBounds(pos)
            && level.getBlockState(pos).canBeReplaced(context);
    }

    private static boolean isPart(BlockState state, Part part) {
        return state.getBlock() instanceof NavigationMarkBlock && state.getValue(PART) == part;
    }

    public enum Part implements StringRepresentable {
        MAIN("main", 0),
        MIDDLE("middle", 1),
        UPPER("upper", 2);

        private final String serializedName;
        private final int offset;

        Part(String serializedName, int offset) {
            this.serializedName = serializedName;
            this.offset = offset;
        }

        public int offset() {
            return offset;
        }

        private Direction requiredNeighborDirection() {
            return this == MAIN ? Direction.UP : Direction.DOWN;
        }

        private Part requiredNeighborPart() {
            return switch (this) {
                case MAIN -> MIDDLE;
                case MIDDLE -> MAIN;
                case UPPER -> MIDDLE;
            };
        }

        @Override
        public String getSerializedName() {
            return serializedName;
        }
    }
}
