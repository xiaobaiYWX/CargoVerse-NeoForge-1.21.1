package cn.or15.cargoverse.registration;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoRemovalHelper;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.trade.PlayerShippingStyleSavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Deletes the license profile and provider starter equipment, preserving purchased assets. */
public final class PlayerLicenseCancellationService {
    private PlayerLicenseCancellationService() {
    }

    public static boolean cancel(ServerPlayer player) {
        if (player == null) return false;
        ServerLevel level = player.serverLevel();
        UUID playerId = player.getUUID();
        PlayerShippingProfileSavedData profiles =
            PlayerShippingProfileSavedData.get(level);
        List<Long> starterContainerIds = starterContainerIds(
            CargoInstanceRepository.get(level).ownedBy(playerId));
        if (!profiles.unregister(playerId)) return false;
        CargoShippingLicenseSavedData.get(level).resetExperience(playerId);
        PlayerShippingStyleSavedData.get(level).reset(playerId);
        starterContainerIds.forEach(containerId ->
            CargoRemovalHelper.request(level, containerId));
        return true;
    }

    static List<Long> starterContainerIds(
        Collection<CargoContainerInstance> ownedAssets) {
        if (ownedAssets == null || ownedAssets.isEmpty()) return List.of();
        return ownedAssets.stream()
            .filter(java.util.Objects::nonNull)
            .filter(CargoContainerInstance::starterContainer)
            .map(CargoContainerInstance::containerId)
            .filter(id -> id > 0L)
            .sorted()
            .toList();
    }
}
