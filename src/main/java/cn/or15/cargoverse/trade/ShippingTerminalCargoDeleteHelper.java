package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.CargoSpawnerBlockEntity;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoRemovalHelper;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.currency.CurrencyService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class ShippingTerminalCargoDeleteHelper {
    private ShippingTerminalCargoDeleteHelper() {
    }

    public static DeleteResult tryDelete(ServerPlayer player, long cargoBoxId) {
        if (player == null || cargoBoxId <= 0L) {
            return DeleteResult.failure(Component.translatable("message.cargoverse.shipping_terminal.delete.not_found"));
        }
        ServerLevel level = player.serverLevel();
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        CargoContainerInstance instance = repository.findOwnedById(player.getUUID(), cargoBoxId);
        if (instance == null) {
            return DeleteResult.failure(Component.translatable("message.cargoverse.shipping_terminal.delete.not_found"));
        }
        boolean invalid = instance.isInvalid() || instance.hasCargo() && instance.load().isInvalid();

        int totalPurchasePrice = instance.container().purchasePrice()
            + (instance.hasCargo() ? instance.load().acquisitionCost() : 0);
        int refund = invalid ? 0 : Math.max(0, totalPurchasePrice / 2);
        String refundItemId = safe(instance.hasCargo() && !instance.load().settlementCurrencyId().isBlank()
            ? instance.load().settlementCurrencyId() : instance.container().purchaseCurrencyId());
        if (refund > 0 && !CurrencyService.isValid(refundItemId)) {
            return DeleteResult.failure(Component.translatable("message.cargoverse.shipping_terminal.delete.invalid_refund_item", refundItemId));
        }

        boolean removed = CargoRemovalHelper.remove(level, cargoBoxId);
        if (!removed) {
            if (instance.physical() == null || !"sable".equals(instance.physical().physicsProvider())) {
                return DeleteResult.failure(Component.translatable("message.cargoverse.shipping_terminal.delete.failed"));
            }
            // A dedicated server commonly unloads a distant Sable sublevel while its cargo entry remains visible.
            // Keep the physical metadata as a persistent deletion tombstone and finish removal when Sable loads it.
            repository.queuePhysicalRemoval(cargoBoxId);
        }

        clearSpawnerIfMatched(level, instance);
        if (removed) repository.removeOwned(player.getUUID(), cargoBoxId);
        if (refund > 0) {
            CurrencyService.give(player, refundItemId, refund);
            return DeleteResult.success(Component.translatable("message.cargoverse.shipping_terminal.delete.refunded", payoutItemName(refundItemId), refund));
        } else if (invalid) {
            return DeleteResult.success(Component.translatable("message.cargoverse.shipping_terminal.delete.invalid_deleted"));
        } else {
            return DeleteResult.success(Component.translatable("message.cargoverse.shipping_terminal.delete.deleted"));
        }
    }

    public record DeleteResult(boolean success, Component message) {
        public static DeleteResult success(Component message) {
            return new DeleteResult(true, message == null ? Component.empty() : message);
        }

        public static DeleteResult failure(Component message) {
            return new DeleteResult(false, message == null ? Component.empty() : message);
        }
    }

    private static void clearSpawnerIfMatched(ServerLevel level, CargoContainerInstance asset) {
        BlockPos pos = asset.sourceTerminal();
        if (level.getBlockEntity(pos) instanceof CargoSpawnerBlockEntity spawner
            && spawner.getLastSpawnedShipId() == asset.containerId()) {
            spawner.clearLastSpawnedData("deleted");
        }
    }

    private static String payoutItemName(String itemId) {
        return CurrencyService.displayName(itemId);
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
