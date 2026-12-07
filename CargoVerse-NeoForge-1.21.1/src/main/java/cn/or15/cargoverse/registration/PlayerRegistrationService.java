package cn.or15.cargoverse.registration;

import cn.or15.cargoverse.blockentity.LicenseRegistrationTerminalBlockEntity;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.data.ManufacturerDefinition;
import cn.or15.cargoverse.manufacturing.builder.CargoBlueprints;
import cn.or15.cargoverse.player.PlayerProfileDefinitionReloadListener;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.trade.TradePointDefinition;
import cn.or15.cargoverse.trade.TradePointDefinitionResolver;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

/** Creates a license and grants the signing manufacturer's printed starter blueprint. */
public final class PlayerRegistrationService {
    private static CreativeCatalog creativeCatalog;

    private PlayerRegistrationService() {}

    public static Component register(ServerPlayer player,
                                     LicenseRegistrationTerminalBlockEntity terminal) {
        var level = player.serverLevel();
        var resolved = RegistrationPointResolver.resolve(level, terminal.getTradePointId())
            .orElse(null);
        if (resolved == null || !resolved.available(level, terminal.getTradePointId()))
            return message("unavailable");
        var tradePoint = TradePointDefinitionResolver.resolve(level,
            terminal.getTradePointId());
        if (tradePoint.manufacturer() == null) return message("unavailable");
        return issue(player, CargoDataReloadListener.INSTANCE.get(),
            tradePoint.manufacturer(), resolved.definition(), false);
    }

    public static List<CreativeOption> creativeOptions() {
        var definitions = CargoDataReloadListener.INSTANCE.snapshot();
        if (creativeCatalog == null || creativeCatalog.definitions() != definitions) {
            var options = new TreeMap<ResourceLocation, CreativeOption>();
            definitions.tradePoints().values().stream()
                .sorted(Comparator.comparing(TradePointDefinition::id))
                .forEach(station -> {
                    var module = station.modules().get(RegistrationPointDefinition.MODULE);
                    if (station.manufacturer() == null || module == null) return;
                    var manufacturer = definitions.cargo().manufacturer(station.manufacturer()).orElse(null);
                    if (manufacturer == null || manufacturer.starterContainer() == null) return;
                    for (var candidate : module.definitionsPool()) {
                        var contract = definitions.registrationPoints().get(candidate.definition());
                        if (candidate.weight() > 0 && contract != null) {
                            options.putIfAbsent(manufacturer.id(), new CreativeOption(manufacturer, contract));
                            break;
                        }
                    }
                });
            creativeCatalog = new CreativeCatalog(definitions, List.copyOf(options.values()));
        }
        return creativeCatalog.options();
    }

    public static Component registerCreative(ServerPlayer player, ResourceLocation manufacturer) {
        if (!player.isCreative()) return message("creative_only");
        var option = creativeOptions().stream()
            .filter(choice -> choice.manufacturer().id().equals(manufacturer))
            .findFirst().orElse(null);
        if (option == null) return message("unavailable");
        return issue(player, CargoDataReloadListener.INSTANCE.get(),
            manufacturer, option.contract(), true);
    }

    private static Component issue(ServerPlayer player, CargoDataSet data,
                                   ResourceLocation manufacturerId,
                                   RegistrationPointDefinition definition,
                                   boolean replaceExisting) {
        var license = PlayerProfileDefinitionReloadListener.INSTANCE.get().license().levels()
            .stream().filter(tier -> tier.level().equals(definition.initialLicenseLevel()))
            .findFirst().orElse(null);
        if (license == null) return message("unavailable");

        var profiles = PlayerShippingProfileSavedData.get(player.serverLevel());
        var manufacturer = data.manufacturer(manufacturerId).orElse(null);
        if (manufacturer == null || manufacturer.starterContainer() == null)
            return message("unavailable");
        // Validate the gift before registering; recipe IDs need not match container IDs.
        var starter = data.container(manufacturer.starterContainer()).orElse(null);
        var recipe = data.manufacturingForContainer(manufacturer.starterContainer()).orElse(null);
        if (starter == null || !starter.isStarter() || !starter.manufacturable()
            || !starter.manufacturer().equals(manufacturer.id()) || recipe == null)
            return message("unavailable");
        var blueprint = CargoBlueprints.create(recipe.id().toString());
        String issuingAuthority = manufacturer.displayName().toComponent()
            .getString();
        if (replaceExisting && profiles.isRegistered(player.getUUID())
            && !manufacturerId.equals(profiles.licenseManufacturer(player.getUUID()))) {
            PlayerLicenseCancellationService.cancel(player);
        }
        var registration = profiles.register(player.getUUID(), player.getGameProfile().getName(),
            System.currentTimeMillis(), issuingAuthority,
            manufacturerId, definition);
        if (registration.newlyRegistered()) {
            profiles.setLicenseExperience(player.getUUID(), license.requiredExperience());
            if (!player.getInventory().add(blueprint)) player.drop(blueprint, false);
        }
        return Component.translatable(registration.newlyRegistered()
            ? "message.cargoverse.player_shipping_profile.registered"
            : "message.cargoverse.player_shipping_profile.already_registered", registration.licenseId());
    }

    private static Component message(String key) {
        return Component.translatable("message.cargoverse.registration." + key);
    }

    public record CreativeOption(ManufacturerDefinition manufacturer, RegistrationPointDefinition contract) {}

    private record CreativeCatalog(CargoDataReloadListener.Definitions definitions, List<CreativeOption> options) {}
}
