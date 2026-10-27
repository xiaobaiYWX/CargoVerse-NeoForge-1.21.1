package cn.or15.cargoverse.block;

import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class DecalInteractionHandler {
    private DecalInteractionHandler() {}

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || event.getLevel().isClientSide) return;
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (!state.is(ModBlocks.AFFIX_DECAL_MARKER.get())) return;
        if(StaticDecalBlock.isWrench(event.getItemStack())) return;
        if(event.isCanceled() || (event.getLevel().getBlockEntity(event.getPos()) instanceof cn.or15.cargoverse.blockentity.CargoDecalAnchorBlockEntity anchor
            && anchor.containerId()>0)) return;
        event.getLevel().setBlock(event.getPos(), state.cycle(AffixDecalMarkerBlock.SLOT), Block.UPDATE_CLIENTS);
        event.getEntity().displayClientMessage(net.minecraft.network.chat.Component.translatable("block.cargoverse.decal_anchor.slot",
            event.getLevel().getBlockState(event.getPos()).getValue(AffixDecalMarkerBlock.SLOT)),true);
    }
}
