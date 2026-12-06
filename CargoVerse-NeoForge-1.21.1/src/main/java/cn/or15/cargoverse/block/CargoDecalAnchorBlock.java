package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.CargoDecalAnchorBlockEntity;
import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Runtime-only display component, created once from a template marker at container generation. */
public class CargoDecalAnchorBlock extends StaticDecalBlock implements EntityBlock,BlockSubLevelAssemblyListener {
    @Override protected com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.Block> codec() {
        return simpleCodec(properties->new CargoDecalAnchorBlock());
    }
    @Override protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack,BlockState state,
        net.minecraft.world.level.Level level,BlockPos pos,net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand,
        net.minecraft.world.phys.BlockHitResult hit) {
        if(isWrench(stack))
            return net.minecraft.world.ItemInteractionResult.FAIL;
        return super.useItemOn(stack,state,level,pos,player,hand,hit);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new CargoDecalAnchorBlockEntity(pos,state); }
    @Override public void afterMove(ServerLevel before,ServerLevel after,BlockState state,BlockPos from,BlockPos to) {
        if(after.getBlockEntity(to) instanceof CargoDecalAnchorBlockEntity anchor && anchor.containerId()>0)
            after.scheduleTick(to,this,1);
    }
    @Override protected void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {
        if(level.getBlockEntity(pos) instanceof CargoDecalAnchorBlockEntity anchor && anchor.containerId()>0
            && !cn.or15.cargoverse.cargo.CargoPhysicalComponents.belongsTo(level,anchor,anchor.containerId(),false)) anchor.unbind();
    }
}
