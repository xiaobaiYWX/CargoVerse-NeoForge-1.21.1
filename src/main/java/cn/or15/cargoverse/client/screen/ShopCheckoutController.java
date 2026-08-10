package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.menu.ShopTerminalMenu;
import cn.or15.cargoverse.network.TriggerShopCheckoutPacket;
import cn.or15.cargoverse.network.UpdateShopTerminalConfigPacket;
import cn.or15.cargoverse.trade.CargoShippingLicense;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

final class ShopCheckoutController {
    private final ShopTerminalMenu menu;
    private final ShopCartState cart;
    private Component feedback = Component.empty();

    ShopCheckoutController(ShopTerminalMenu menu, ShopCartState cart) { this.menu = menu; this.cart = cart; }
    Component feedback() { return feedback; }

    void add(ShopTerminalMenu.CommodityEntry entry, int units) {
        if (entry == null) { feedback = tr("feedback.no_selection"); return; }
        if (!CargoShippingLicense.canPurchase(menu.getLicenseLevel(), entry.requiredLicense())) { feedback = tr("feedback.license_locked", entry.requiredLicense(), menu.getLicenseLevel()); return; }
        if (cart.units(entry.id()) + units > entry.stockRemaining()) { feedback = tr("feedback.purchase_limit"); return; }
        cart.add(entry, units);
        feedback = tr("feedback.added_to_cart");
    }

    void checkout() {
        if (cart.isEmpty()) { feedback = tr("feedback.empty_cart"); return; }
        PacketDistributor.sendToServer(new TriggerShopCheckoutPacket(menu.getBlockPos(), cart.checkoutLines()));
        feedback = tr("feedback.checkout_processing");
    }

    void remove(String commodityId) { cart.remove(commodityId); feedback = Component.empty(); }
    void saveTradePointId(String value) { String id = value == null ? "" : value.trim(); if (!id.equals(menu.getTradePointId())) PacketDistributor.sendToServer(new UpdateShopTerminalConfigPacket(menu.getBlockPos(), id)); }
    void saved() { feedback = tr("feedback.saved"); }
    void setFeedback(String message, boolean success) { feedback = Component.literal(message == null ? "" : message).withStyle(success ? ChatFormatting.GREEN : ChatFormatting.RED); if (success) cart.clear(); }
    private static Component tr(String key, Object... args) { return Component.translatable("screen.cargoverse.shop." + key, args); }
}
