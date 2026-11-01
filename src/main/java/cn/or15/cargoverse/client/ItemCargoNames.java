package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.data.ItemCargoPresentationCatalog;
import cn.or15.cargoverse.cargo.data.ItemCargoPresentation;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.trade.ItemCargoKey;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.Map;

@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class ItemCargoNames {
    private static final ItemCargoPresentationCatalog CATALOG = new ItemCargoPresentationCatalog();
    private ItemCargoNames() {}

    public static Component name(String raw) {
        if(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(raw)==cn.or15.cargoverse.cargo.content.CargoKind.LIVING) return cn.or15.cargoverse.client.gui.LivingWarehouseIcon.name(raw);
        if(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(raw).isFluid()) return cn.or15.cargoverse.client.gui.FluidWarehouseIcon.sample(raw).getHoverName();
        String id = ItemCargoKey.normalize(raw);
        return ItemCargoKey.NONE.id().equals(id) ? Component.translatable("gui.cargoverse.cargo_good.none")
            : CATALOG.displayName(id).equals(id)
                ? net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ItemCargoIcon.itemId(id)).getName(
                    new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ItemCargoIcon.itemId(id))))
                : Component.literal(CATALOG.displayName(id));
    }

    public static @Nullable ResourceLocation icon(String raw) {
        return CATALOG.icon(ItemCargoKey.normalize(raw));
    }

    public static void receive(Map<String, ItemCargoPresentation> entries, boolean first, boolean last) {
        CATALOG.receive(entries, first, last);
        if (last) ItemCargoIcon.clearCache();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        CATALOG.clear();
        ItemCargoIcon.clearCache();
    }
}
