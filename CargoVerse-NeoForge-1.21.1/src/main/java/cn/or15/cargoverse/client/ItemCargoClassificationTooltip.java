package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.data.ItemCargoClassifications;
import cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy;
import cn.or15.cargoverse.cargo.transport.model.TransportPresentation;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import java.math.BigDecimal;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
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
        var itemId = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        appendTo(event.getToolTip(), ClientItemCargoClassifications.detail(itemId));
    }

    static void appendTo(List<Component> tooltip, ItemCargoClassifications.Detail detail) {
        if (detail == null) return;
        if (detail.admission() == ItemAdmissionPolicy.BLOCKED) {
            tooltip.add(Component.translatable("tooltip.cargoverse.transport_blocked").withStyle(ChatFormatting.RED));
            return;
        }
        var traits = TransportPresentation.traitKeys(detail.traits());
        if (!traits.isEmpty()) {
            var names = ComponentUtils.formatList(traits,
                Component.translatable("tooltip.cargoverse.transport_separator"), Component::translatable);
            tooltip.add(Component.translatable("tooltip.cargoverse.transport_protection", names)
                .withStyle(ChatFormatting.GRAY));
        }
        var tier = detail.massTier();
        tooltip.add(Component.translatable("tooltip.cargoverse.transport_mass",
            Component.translatable(tier.translationKey()),
            BigDecimal.valueOf(tier.massPerItem()).stripTrailingZeros().toPlainString())
            .withStyle(ChatFormatting.GRAY));
    }

}
