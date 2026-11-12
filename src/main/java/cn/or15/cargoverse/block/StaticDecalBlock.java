package cn.or15.cargoverse.block;

import cn.or15.cargoverse.cargo.CargoProtectionHandler;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class StaticDecalBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DecalSize> SIZE = EnumProperty.create("size", DecalSize.class);

    public StaticDecalBlock() {
        this(DecalSize.ONE);
    }

    protected StaticDecalBlock(DecalSize defaultSize) {
        super(Properties.of()
            .mapColor(MapColor.NONE)
            .strength(0.2F)
            .sound(SoundType.WOOL)
            .noCollission()
            .noOcclusion()
            .pushReaction(PushReaction.DESTROY));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SIZE, defaultSize));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(properties -> new StaticDecalBlock());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return face.getAxis().isHorizontal()
            ? defaultBlockState().setValue(FACING, face)
            : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        if (!isWrench(stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide
            && CargoProtectionHandler.isCargoBlock(level, pos)
            && !CargoProtectionHandler.canBypassProtection(player)) {
            return ItemInteractionResult.FAIL;
        }
        if (!level.isClientSide) level.setBlock(pos, state.setValue(SIZE, nextSize(state.getValue(SIZE))), Block.UPDATE_CLIENTS);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    protected DecalSize nextSize(DecalSize current) { return current.nextSquare(); }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case NORTH -> box(1, 1, 15, 15, 15, 16);
            case SOUTH -> box(1, 1, 0, 15, 15, 1);
            case WEST -> box(15, 1, 1, 16, 15, 15);
            case EAST -> box(0, 1, 1, 1, 15, 15);
            default -> Shapes.empty();
        };
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override public BlockState mirror(BlockState state, Mirror mirror) { return rotate(state, mirror.getRotation(state.getValue(FACING))); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SIZE);
    }

    protected static boolean isWrench(ItemStack stack) {
        ResourceLocation id = stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem());
        return ResourceLocation.fromNamespaceAndPath("create", "wrench").equals(id);
    }

    public enum DecalSize implements StringRepresentable {
        ONE("1x1"), TWO("2x2"), THREE("3x3"), WIDE_ONE("1x3"), WIDE_TWO("2x6"), WIDE_THREE("3x9");
        private final String name;
        DecalSize(String name) { this.name = name; }
        public DecalSize nextSquare() { return this == ONE ? TWO : this == TWO ? THREE : ONE; }
        @Override public String getSerializedName() { return name; }
    }
}
