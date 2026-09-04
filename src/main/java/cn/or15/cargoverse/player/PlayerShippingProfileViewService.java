package cn.or15.cargoverse.player;

import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.trade.CargoShippingLicense;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.trade.PlayerShippingStyleSavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Builds the authoritative snapshot consumed by every shipping-profile page.
 * New chapters add their server-side data here instead of coupling it to the
 * item that opens the book.
 */
public final class PlayerShippingProfileViewService {
    private PlayerShippingProfileViewService() {
    }

    public static PlayerShippingProfileViewData create(ServerLevel level,
                                                       ServerPlayer player) {
        PlayerShippingProfileSavedData profiles =
            PlayerShippingProfileSavedData.get(level);
        if (!profiles.isRegistered(player.getUUID())) {
            return PlayerShippingProfileViewData.unregistered(
                player.getUUID(), player.getGameProfile().getName());
        }

        int experience = CargoShippingLicenseSavedData.get(level)
            .getExperience(player.getUUID());
        CargoShippingLicense.Progress progress =
            CargoShippingLicense.progress(experience);
        int remainingDispatchPoints = CargoInstanceRepository.get(level)
            .dispatchPointUsage(player.getUUID(), progress.currentLevel())
            .available();
        PlayerProfileDefinition.RadarChart radarConfig =
            PlayerProfileDefinitionReloadListener.INSTANCE.get().radarChart();
        PlayerShippingProfileRadarData radarData =
            PlayerShippingStyleSavedData.get(level).radarData(
                player.getUUID(), radarConfig);

        return profiles.view(player.getUUID(),
            player.getGameProfile().getName(), progress.currentLevel(),
            progress.progressRatio(), remainingDispatchPoints, radarData);
    }
}
