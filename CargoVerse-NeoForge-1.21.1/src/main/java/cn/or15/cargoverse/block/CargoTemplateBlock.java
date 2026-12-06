package cn.or15.cargoverse.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public class CargoTemplateBlock extends Block {
    public CargoTemplateBlock(MapColor mapColor) {
        this(mapColor, SoundType.METAL);
    }

    public CargoTemplateBlock(MapColor mapColor, SoundType soundType) {
        super(BlockBehaviour.Properties.of()
            .mapColor(mapColor)
            .strength(-1.0F, 3600000.0F)
            .sound(soundType)
            .noLootTable()
            .pushReaction(PushReaction.BLOCK));
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return 0.0F;
    }
}
