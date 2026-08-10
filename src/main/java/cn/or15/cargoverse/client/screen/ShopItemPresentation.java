package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.ShopTerminalMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class ShopItemPresentation {
    private ShopItemPresentation() {}

    static Component name(ShopTerminalMenu.CommodityEntry entry) {
        return entry.displayName() != null && !entry.displayName().isBlank() ? Component.literal(entry.displayName()) : name(entry.itemId());
    }

    static Component name(String itemId) {
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) return Component.literal(itemId);
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == null || item == net.minecraft.world.item.Items.AIR
            ? Component.literal(itemId).withStyle(ChatFormatting.RED) : Component.translatable(item.getDescriptionId());
    }

    static ItemStack stack(String itemId) {
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == null || item == net.minecraft.world.item.Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    static Component price(String currencyId, int price) {
        return Component.literal("").append(name(currencyId)).append(Component.literal(" x" + price));
    }
}
