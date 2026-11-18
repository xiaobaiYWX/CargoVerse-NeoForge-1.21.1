package cn.or15.cargoverse.item;

import cn.or15.cargoverse.playertrade.*;
import net.minecraft.ChatFormatting;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import java.util.UUID;

/** Configures compatible terminals first; all other blocks retain ordinary placement semantics. */
public final class TunnelLinkerItem extends BlockItem {
    public record Target(String dimension,BlockPos pos,UUID id) {}
    public TunnelLinkerItem(Block block){super(block,new Properties().stacksTo(1));}
    public static Target target(ItemStack stack) {
        var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound("TunnelTarget");
        return data.hasUUID("Id")&&!data.getString("Dimension").isBlank()
            ?new Target(data.getString("Dimension"),BlockPos.of(data.getLong("Pos")),data.getUUID("Id")):null;
    }
    public static boolean compatible(net.minecraft.world.level.block.entity.BlockEntity device) {
        return device instanceof cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity
            || device instanceof cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity auxiliary && auxiliary.isWarehouseTerminal();
    }
    public static void configure(ItemStack stack,net.minecraft.world.level.block.entity.BlockEntity device) {
        var inventory=PlayerTradeInventory.at(device);if(!compatible(device)||inventory==null)throw new IllegalArgumentException("Not a storage terminal");
        var target=new CompoundTag();target.putUUID("Id",inventory.id());target.putLong("Pos",device.getBlockPos().asLong());target.putString("Dimension",device.getLevel().dimension().location().toString());
        CustomData.update(DataComponents.CUSTOM_DATA,stack,data->data.put("TunnelTarget",target));
    }
    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        if (!PlayerTradeLogisticsEndpoints.accepts(state)) return InteractionResult.PASS;
        var root = PlayerTradeLogisticsEndpoints.controller(pos, state);
        if (level instanceof net.minecraft.server.level.ServerLevel server && !PlayerTradeLogisticsEndpoints.loaded(server, root)) return InteractionResult.FAIL;
        if (level.isClientSide && !level.getChunkSource().hasChunk(root.getX() >> 4, root.getZ() >> 4)) return InteractionResult.FAIL;
        var device = level.getBlockEntity(root);
        if (!compatible(device)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.FAIL;
        if (!PlayerTradeFacilityAccess.requireStatic(player, pos)) return InteractionResult.FAIL;
        device = PlayerTradeLogisticsEndpoints.resolve(player.serverLevel(), pos);
        if (compatible(device) && PlayerTradeStationBinding.canManage(player, device)) {
            configure(stack, device);
            player.displayClientMessage(Component.translatable("message.cargoverse.tunnel_linker.selected"), true);
            return InteractionResult.SUCCESS;
        }
        player.displayClientMessage(Component.translatable("message.cargoverse.tunnel_linker.denied"), true);
        return InteractionResult.FAIL;
    }
    @Override public InteractionResult place(BlockPlaceContext context) {
        if (context.getPlayer() instanceof ServerPlayer player
            && !PlayerTradeFacilityAccess.requireStatic(player, context.getClickedPos())) return InteractionResult.FAIL;
        return super.place(context);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (target(stack) == null) return InteractionResultHolder.pass(stack);
        if (!level.isClientSide) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.remove("TunnelTarget"));
            player.displayClientMessage(Component.translatable("message.cargoverse.tunnel_linker.cleared"), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
    @Override public boolean isFoil(ItemStack stack) { return target(stack) != null || super.isFoil(stack); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> lines, TooltipFlag flag) {
        if (target(stack) != null) {
            lines.add(Component.translatable("message.cargoverse.tunnel_linker.selected").withStyle(ChatFormatting.GOLD));
        }
    }
}
