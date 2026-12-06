package cn.or15.cargoverse.item;

import cn.or15.cargoverse.blockentity.LogisticsTunnelEntranceBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Copy an entrance frequency, then place more entrances in that network. Blank items create new networks. */
public final class LogisticsTunnelEntranceItem extends BlockItem {
    public LogisticsTunnelEntranceItem(Block block) { super(block,new Properties()); }
    public static UUID frequency(ItemStack stack) {
        var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return data.hasUUID("TunnelNetwork")?data.getUUID("TunnelNetwork"):null;
    }
    @Override public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext context) {
        var level=context.getLevel();var pos=context.getClickedPos();
        if(!(level.getBlockEntity(pos) instanceof LogisticsTunnelEntranceBlockEntity entrance))return InteractionResult.PASS;
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!(context.getPlayer() instanceof ServerPlayer player)||!PlayerTradeFacilityAccess.requireStatic(player,pos))return InteractionResult.FAIL;
        CustomData.update(DataComponents.CUSTOM_DATA,stack,data->data.putUUID("TunnelNetwork",entrance.networkId()));
        player.displayClientMessage(Component.translatable("message.cargoverse.tunnel_entrance.copied"),true);
        return InteractionResult.SUCCESS;
    }
    @Override public InteractionResult place(BlockPlaceContext context) {
        if(context.getPlayer() instanceof ServerPlayer player&&!PlayerTradeFacilityAccess.requireStatic(player,context.getClickedPos()))return InteractionResult.FAIL;
        return super.place(context);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);if(frequency(stack)==null)return InteractionResultHolder.pass(stack);
        if(!level.isClientSide) {
            CustomData.update(DataComponents.CUSTOM_DATA,stack,data->data.remove("TunnelNetwork"));
            player.displayClientMessage(Component.translatable("message.cargoverse.tunnel_entrance.cleared"),true);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
    @Override public boolean isFoil(ItemStack stack) { return frequency(stack)!=null||super.isFoil(stack); }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag) {
        var frequency=frequency(stack);
        if(frequency!=null)lines.add(Component.translatable("message.cargoverse.tunnel_entrance.network",frequency.toString()).withStyle(ChatFormatting.GOLD));
    }
}
