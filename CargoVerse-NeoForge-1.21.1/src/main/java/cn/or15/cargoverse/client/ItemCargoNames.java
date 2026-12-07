package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
import cn.or15.cargoverse.cargo.data.ItemCargoPresentation;
import cn.or15.cargoverse.cargo.data.ItemCargoPresentationCatalog;
import cn.or15.cargoverse.client.gui.FluidWarehouseIcon;
import cn.or15.cargoverse.client.gui.ItemCargoIcon;
import cn.or15.cargoverse.client.gui.LivingWarehouseIcon;
import cn.or15.cargoverse.trade.ItemCargoKey;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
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

    public static Component name(String raw, Component exactName) {
        return exactName.equals(Component.empty()) ? name(raw) : exactName;
    }

    public static Component name(String raw) {
        String id = ItemCargoKey.normalize(raw);
        if (ItemCargoKey.NONE.id().equals(id)) return Component.translatable("gui.cargoverse.cargo_good.none");

        var kind = CargoSelectors.kind(id);
        if (kind == CargoKind.LIVING) return LivingWarehouseIcon.name(id);
        if (kind.isFluid()) return FluidWarehouseIcon.sample(id).getHoverName();
        var catalogName = CATALOG.displayName(id);
        if (catalogName != null && !catalogName.equals(Component.empty())) return catalogName;
        return new ItemStack(BuiltInRegistries.ITEM.get(ItemCargoIcon.itemId(id))).getHoverName();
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
