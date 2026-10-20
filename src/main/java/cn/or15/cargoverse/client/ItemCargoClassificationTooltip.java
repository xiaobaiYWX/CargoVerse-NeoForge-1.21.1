package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class ItemCargoClassificationTooltip {
    private ItemCargoClassificationTooltip() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onTooltip(ItemTooltipEvent event) {
        var player = event.getEntity();
        // Search-tree/tooltips built without a live player must not gain worn-goggle metadata.
        if (player == null || !player.level().isClientSide || event.getItemStack().isEmpty()
            || !GogglesItem.isWearingGoggles(player)) return;
        var type = ClientItemCargoClassifications.resolve(BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem()));
        if (type == null) return;
        var category = Component.translatable(type.translationKey())
            .withStyle(style -> style.withColor(CargoClassColors.color(type)));
        event.getToolTip().add(Component.translatable("tooltip.cargoverse.transport_class", category)
            .withStyle(ChatFormatting.GRAY));
    }

}
