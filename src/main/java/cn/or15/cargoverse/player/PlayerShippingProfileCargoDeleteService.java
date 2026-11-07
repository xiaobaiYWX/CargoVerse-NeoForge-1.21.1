package cn.or15.cargoverse.player;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoRemovalHelper;
import cn.or15.cargoverse.trade.PlayerShippingStyleSavedData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Permanent, no-refund deletion initiated from the shipping profile. */
public final class PlayerShippingProfileCargoDeleteService {
    private PlayerShippingProfileCargoDeleteService() {
    }

    public static Result delete(ServerPlayer player, long containerId) {
        if (player == null || containerId <= 0L) {
            return Result.failure(message("not_found"));
        }
        ServerLevel level = player.serverLevel();
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        CargoContainerInstance instance = repository.findOwnedById(
            player.getUUID(), containerId);
        boolean starterAsset = instance != null && instance.starterContainer();
        if (instance == null || "building".equals(instance.status()) || (!instance.isActive() && !starterAsset)) {
            return Result.failure(message("not_found"));
        }

        if (!repository.isRemovalPending(containerId) && instance.hasCargo()) {
            PlayerCareerStatisticsSavedData.get(level).recordCargoLoss(
                player.getUUID(), instance.load().units());
        }
        CargoRemovalHelper.request(level, containerId);
        // Revocation is immediate; pending physical cleanup cannot operate as owned equipment.
        PlayerShippingStyleSavedData.get(level).discardPendingLeg(
            player.getUUID(), containerId);
        return Result.success(message("deleted"));
    }

    private static Component message(String suffix) {
        return Component.translatable(
            "message.cargoverse.player_shipping_profile.cargo_delete."
                + suffix);
    }

    public record Result(boolean success, Component message) {
        static Result success(Component message) {
            return new Result(true, message);
        }

        static Result failure(Component message) {
            return new Result(false, message);
        }
    }
}
