package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.PlayerBioPackerBlockEntity;
import cn.or15.cargoverse.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Two-column recognition station. The mast has a ground-level biological area anchor. */
public final class PlayerBioPackerBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING =
        BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part",
        Part.class);
    public PlayerBioPackerBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(3.0F, 1200.0F)
            .sound(SoundType.COPPER).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING,
            Direction.NORTH).setValue(PART, Part.CONTROLLER));
    }

    @Override protected MapCodec<? extends PlayerBioPackerBlock> codec() {
        return simpleCodec(ignored -> new PlayerBioPackerBlock());
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos controller = context.getClickedPos();
        for (Part part : Part.values()) {
            if (part == Part.CONTROLLER) continue;
            BlockPos target = part.position(controller, facing);
            if (context.getLevel().isOutsideBuildHeight(target)
                || !context.getLevel().getWorldBorder().isWithinBounds(target)
                || !context.getLevel().getBlockState(target).canBeReplaced(context)) {
                return null;
            }
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                                      @Nullable LivingEntity placer,
                                      ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || state.getValue(PART) != Part.CONTROLLER) return;
        for (Part part : Part.values()) {
            if (part != Part.CONTROLLER) {
                level.setBlock(part.position(pos, state.getValue(FACING)),
                    state.setValue(PART, part), Block.UPDATE_ALL);
            }
        }
    }

    @Override protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level,
                                             BlockPos pos,
                                             CollisionContext context) {
        if (state.getValue(PART) == Part.MAST) return Block.box(5, 0, 5, 11, 4, 11);
        if (state.getValue(PART) == Part.RIGHT) return Shapes.or(Block.box(0, 0, 0, 16, 4, 16), Block.box(5, 4, 5, 11, 16, 11));
        return Shapes.block();
    }

    @Override protected VoxelShape getCollisionShape(BlockState state,
                                                      BlockGetter level,
                                                      BlockPos pos,
                                                      CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.CONTROLLER
            ? ModBlockEntities.PLAYER_BIO_PACKER.get().create(pos, state)
            : null;
    }

    @Nullable
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
        Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(PART) != Part.CONTROLLER) {
            return null;
        }
        return createTickerHelper(type,
            ModBlockEntities.PLAYER_BIO_PACKER.get(),
            PlayerBioPackerBlockEntity::serverTick);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack,
                                                         BlockState state,
                                                         Level level,
                                                         BlockPos pos,
                                                         Player player,
                                                         InteractionHand hand,
                                                         BlockHitResult hit) {
        if (stack.is(com.simibubi.create.AllItems.WRENCH.get())) {
            if (level.isClientSide) return ItemInteractionResult.sidedSuccess(true);
            if (player instanceof ServerPlayer serverPlayer) {
                var result = cn.or15.cargoverse.playertrade.PlayerTradeAreaFormationService.form(serverPlayer.serverLevel(), pos, player.getUUID());
                player.displayClientMessage(Component.translatable(result.translationKey()), true);
            }
            return ItemInteractionResult.sidedSuccess(false);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                          Player player, BlockHitResult hit) {
        if(player instanceof ServerPlayer manager) {
            var device=cn.or15.cargoverse.playertrade.PlayerTradeLogisticsEndpoints.resolve(manager.serverLevel(),pos);
            if(device instanceof cn.or15.cargoverse.playertrade.PlayerTradePointBoundComponent
                && cn.or15.cargoverse.playertrade.PlayerTradeStationBinding.canManage(manager,device)
                && cn.or15.cargoverse.menu.PlayerTradeInventoryMenu.open(manager,device))return InteractionResult.SUCCESS;
        }

        if (!level.isClientSide && level.getBlockEntity(controllerPosition(pos, state)) instanceof PlayerBioPackerBlockEntity packer) {
            player.displayClientMessage(Component.translatable(packer.isAreaUsable()
                ? (packer.core() == null ? "message.cargoverse.bio_packer.disconnected" : "message.cargoverse.bio_packer.ready")
                : "message.cargoverse.bio_packer.form_area"), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override protected void onRemove(BlockState state, Level level,
                                      BlockPos pos, BlockState newState,
                                      boolean movedByPiston) {
        BlockPos controller = controllerPosition(pos, state);
        Direction facing = state.getValue(FACING);
        TerminalControllerLifecycle.removeTerminal(level, pos, state, newState,
            PART, Part.CONTROLLER, List.of(Part.values()),
            part -> part.position(controller, facing), () -> {
                if (level.getBlockEntity(controller)
                    instanceof PlayerBioPackerBlockEntity terminal) {
                    terminal.dissolveArea();
                    terminal.unbind();
                }
            });
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override public float getDestroyProgress(BlockState state, Player player,
                                              BlockGetter level, BlockPos pos) {
        BlockPos controller = controllerPosition(pos, state);
        if (level.getBlockEntity(controller)
            instanceof PlayerBioPackerBlockEntity terminal) {
            if (terminal.ownerId() != null
                    && !terminal.ownerId().equals(player.getUUID())) {
                return 0.0F;
            }
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override protected void createBlockStateDefinition(
        StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    public static BlockPos controllerPosition(BlockPos pos, BlockState state) {
        Part part = state.getValue(PART);
        return pos.relative(state.getValue(FACING).getClockWise(), -part.localX).below(part.localY);
    }

    public static boolean isComplete(BlockGetter level, BlockPos controller, BlockState state) {
        if (!(state.getBlock() instanceof PlayerBioPackerBlock) || state.getValue(PART) != Part.CONTROLLER) return false;
        for (Part part : Part.values()) {
            BlockState member = level.getBlockState(part.position(controller, state.getValue(FACING)));
            if (!member.equals(state.setValue(PART, part))) return false;
        }
        return true;
    }

    public enum Part implements StringRepresentable {
        CONTROLLER("controller", 0, 0), RIGHT("right", 1, 0), MAST("mast", 1, 1);
        private final String name;
        private final int localX, localY;
        Part(String name, int x, int y) { this.name=name; this.localX=x; this.localY=y; }
        public BlockPos position(BlockPos controller, Direction facing) {
            return controller.relative(facing.getClockWise(), localX).above(localY);
        }
        @Override public String getSerializedName() { return name; }
    }
}
