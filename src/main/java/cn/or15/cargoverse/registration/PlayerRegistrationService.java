package cn.or15.cargoverse.registration;

import cn.or15.cargoverse.blockentity.LicenseRegistrationTerminalBlockEntity;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.player.PlayerProfileDefinitionReloadListener;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.trade.TradePointDefinitionResolver;
import cn.or15.cargoverse.manufacturing.builder.CargoBlueprints;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Creates a license and grants the signing manufacturer's printed starter blueprint. */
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
        if (manufacturer == null || manufacturer.starterContainer() == null)
            return message("unavailable");
        // Validate the gift before registering; recipe IDs need not match container IDs.
        var data = CargoDataReloadListener.INSTANCE.get();
        var starter = data.container(manufacturer.starterContainer()).orElse(null);
        var recipe = data.manufacturingForContainer(manufacturer.starterContainer()).orElse(null);
        if (starter == null || !starter.isStarter() || !starter.manufacturable()
            || !starter.manufacturer().equals(manufacturer.id()) || recipe == null)
            return message("unavailable");
        var blueprint = CargoBlueprints.create(recipe.id().toString());
        String issuingAuthority = manufacturer.displayName().toComponent()
            .getString();
        var registration = profiles.register(player.getUUID(), player.getGameProfile().getName(),
            System.currentTimeMillis(), issuingAuthority,
            tradePoint.manufacturer(), definition);
        if (registration.newlyRegistered()) {
            CargoShippingLicenseSavedData.get(level).setExperience(player.getUUID(), license.requiredExperience());
            if (!player.getInventory().add(blueprint)) player.drop(blueprint, false);
        }
        return Component.translatable(registration.newlyRegistered()
            ? "message.cargoverse.player_shipping_profile.registered"
            : "message.cargoverse.player_shipping_profile.already_registered", registration.licenseId());
    }

    private static Component message(String key) {
        return Component.translatable("message.cargoverse.registration." + key);
    }
}
