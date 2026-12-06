package cn.or15.cargoverse.item;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.manufacturing.builder.*;
import cn.or15.cargoverse.network.OpenCargoBlueprintPacket;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CargoBlueprintItem extends Item {
    public static final ResourceLocation WRITTEN_PROPERTY =
            ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "written");

    public CargoBlueprintItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return !CargoBlueprints.isBlank(stack) || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
            List<Component> tooltip, TooltipFlag flag) {
        if (!CargoBlueprints.isBlank(stack)) {
            tooltip.add(Component.translatable("item.cargoverse.cargo_blueprint.details_hint")
                    .withStyle(ChatFormatting.GRAY));
        }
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
