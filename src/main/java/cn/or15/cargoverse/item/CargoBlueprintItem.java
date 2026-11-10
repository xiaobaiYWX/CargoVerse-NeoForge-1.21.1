package cn.or15.cargoverse.item;

import cn.or15.cargoverse.manufacturing.builder.*;
import cn.or15.cargoverse.network.OpenCargoBlueprintPacket;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CargoBlueprintItem extends Item {
    public CargoBlueprintItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (CargoBlueprints.isBlank(stack)) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer server) {
            var details = CargoBlueprintDetails.resolve(server.serverLevel(), stack);
            if (details.isEmpty())
                server.displayClientMessage(
                        Component.translatable("screen.cargoverse.blueprint.unavailable"), true);
            else
                PacketDistributor.sendToPlayer(server, new OpenCargoBlueprintPacket(level.dimension().location(), CargoBlueprints.recipe(stack), details.get()));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return context.getPlayer() == null
                ? InteractionResult.PASS
                : use(context.getLevel(), context.getPlayer(), context.getHand()).getResult();
    }
}
