package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.CargoMassPlaceholderBlockEntity;
import com.mojang.serialization.MapCodec;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class CargoMassPlaceholderBlock extends BaseEntityBlock implements BlockSubLevelAssemblyListener {
    public CargoMassPlaceholderBlock() {
        super(Properties.of()
            .mapColor(MapColor.COLOR_YELLOW)
            .strength(-1.0F, 3_600_000.0F)
            .sound(SoundType.METAL)
            .noLootTable()
            .pushReaction(PushReaction.BLOCK));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(properties -> new CargoMassPlaceholderBlock());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CargoMassPlaceholderBlockEntity(pos, state);
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return 0.0F;
    }

    @Override
    public void afterMove(ServerLevel originalLevel,
                          ServerLevel resultingLevel,
                          BlockState originalState,
                          BlockPos originalPos,
                          BlockPos resultingPos) {
        if(resultingLevel.getBlockEntity(resultingPos) instanceof CargoMassPlaceholderBlockEntity component && component.containerId()>0)
            resultingLevel.scheduleTick(resultingPos,this,1);
        if (!(resultingLevel.getBlockEntity(resultingPos) instanceof CargoMassPlaceholderBlockEntity placeholder)
            || placeholder.getAssignedMass() <= 0.0D) {
            return;
        }
        SubLevel subLevel = Sable.HELPER.getContaining(resultingLevel, resultingPos);
        if (!(subLevel instanceof ServerSubLevel serverSubLevel)) {
            return;
        }
        SubLevelContainer.getContainer(resultingLevel).physicsSystem().updateMassDataFromBlockChange(
            serverSubLevel,
            resultingPos,
            Blocks.AIR.defaultBlockState(),
            resultingLevel.getBlockState(resultingPos),
            true
        );
    }

    @Override protected void tick(BlockState state,ServerLevel level,BlockPos pos,net.minecraft.util.RandomSource random) {
        if(level.getBlockEntity(pos) instanceof CargoMassPlaceholderBlockEntity anchor && anchor.containerId()>0
            && !cn.or15.cargoverse.cargo.CargoPhysicalComponents.belongsTo(level,anchor,anchor.containerId(),true)) {
            anchor.unbind();
            SubLevel body=Sable.HELPER.getContaining(level,pos);
            if(body instanceof ServerSubLevel sub) {
                var physics=SubLevelContainer.getContainer(level).physicsSystem();
                sub.buildMassTracker(); sub.updateMergedMassData((float)physics.getPartialPhysicsTick());
                physics.getPipeline().onStatsChanged(sub); physics.getPipeline().wakeUp(sub);
            }
        }
    }
}
