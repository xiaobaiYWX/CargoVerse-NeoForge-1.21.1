package cn.or15.cargoverse.registration;

import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.trade.PlayerShippingStyleSavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** Deletes the registration and blueprint entitlement, preserving all constructed cargo assets. */
public final class PlayerLicenseCancellationService {
    private PlayerLicenseCancellationService() {
    }

    public static boolean cancel(ServerPlayer player) {
        if (player == null) return false;
        ServerLevel level = player.serverLevel();
        UUID playerId = player.getUUID();
        PlayerShippingProfileSavedData profiles =
            PlayerShippingProfileSavedData.get(level);
        if (!profiles.unregister(playerId)) return false;
        CargoShippingLicenseSavedData.get(level).resetExperience(playerId);
        PlayerShippingStyleSavedData.get(level).reset(playerId);
        return true;
    }

}
