package cn.or15.cargoverse.registration;

import cn.or15.cargoverse.blockentity.LicenseRegistrationTerminalBlockEntity;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.player.PlayerProfileDefinitionReloadListener;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.trade.TradePointDefinitionResolver;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Creates a player license, its starter entitlement and one-time item rewards. */
public final class PlayerRegistrationService {
    private PlayerRegistrationService() {}

    public static Component register(ServerPlayer player,
                                     LicenseRegistrationTerminalBlockEntity terminal) {
        var level = player.serverLevel();
        var resolved = RegistrationPointResolver.resolve(level, terminal.getTradePointId())
            .orElse(null);
        if (resolved == null || !resolved.available(level, terminal.getTradePointId()))
            return message("unavailable");
        var definition = resolved.definition();
        var license = PlayerProfileDefinitionReloadListener.INSTANCE.get().license().levels()
            .stream().filter(tier -> tier.level().equals(definition.initialLicenseLevel()))
            .findFirst().orElse(null);
        if (license == null) return message("unavailable");

        var profiles = PlayerShippingProfileSavedData.get(level);
        var tradePoint = TradePointDefinitionResolver.resolve(level,
            terminal.getTradePointId());
        if (tradePoint.manufacturer() == null) return message("unavailable");
        var manufacturer = CargoDataReloadListener.INSTANCE.get()
            .manufacturer(tradePoint.manufacturer()).orElse(null);
        if (manufacturer == null) return message("unavailable");
        String issuingAuthority = manufacturer.displayName().toComponent()
            .getString();
        var registration = profiles.register(player.getUUID(), player.getGameProfile().getName(),
            System.currentTimeMillis(), issuingAuthority,
            tradePoint.manufacturer(), definition);
        if (registration.newlyRegistered()) {
            CargoShippingLicenseSavedData.get(level).setExperience(player.getUUID(), license.requiredExperience());
            for (var reward : definition.items()) {
                var item = BuiltInRegistries.ITEM.get(reward.item());
                int remaining = reward.count();
                while (remaining > 0) {
                    ItemStack stack = new ItemStack(item, Math.min(remaining, item.getDefaultMaxStackSize()));
                    remaining -= stack.getCount();
                    if (!player.getInventory().add(stack)) player.drop(stack, false);
                }
            }
        }
        return Component.translatable(registration.newlyRegistered()
            ? "message.cargoverse.player_shipping_profile.registered"
            : "message.cargoverse.player_shipping_profile.already_registered", registration.licenseId());
    }

    private static Component message(String key) {
        return Component.translatable("message.cargoverse.registration." + key);
    }
}
