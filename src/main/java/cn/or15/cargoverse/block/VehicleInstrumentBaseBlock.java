package cn.or15.cargoverse.block;

import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentModules;
import cn.or15.cargoverse.blockentity.VehicleInstrumentBlockEntity;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/** Only the modular housing needs count-dependent geometry; fixed and legacy housings do not. */
public final class VehicleInstrumentBaseBlock extends VehicleInstrumentBlock {
    public static final IntegerProperty INSTRUMENTS =
        IntegerProperty.create("instruments", 0, VehicleInstrumentModules.MAX_SIZE);

    public VehicleInstrumentBaseBlock() {
        this(Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 6.0F).sound(SoundType.METAL).noOcclusion());
    }

    private VehicleInstrumentBaseBlock(Properties properties) {
        super(null, properties);
        registerDefaultState(defaultBlockState().setValue(INSTRUMENTS, 0));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        // Leave secondary use to the existing wrench pickup/destruction path.
        if (player.isShiftKeyDown() || !AllItems.WRENCH.isIn(stack)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (player.isSpectator() || !player.getAbilities().mayBuild || !level.mayInteract(player, pos)) {
            return ItemInteractionResult.FAIL;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof VehicleInstrumentBlockEntity instrument) {
            ItemStack removed = instrument.removeNextModule();
            if (!removed.isEmpty()) {
                player.getInventory().placeItemBackInInventory(removed);
                IWrenchable.playRemoveSound(level, pos);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected MapCodec<? extends VehicleInstrumentBaseBlock> codec() {
        return simpleCodec(VehicleInstrumentBaseBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(INSTRUMENTS);
    }
}
