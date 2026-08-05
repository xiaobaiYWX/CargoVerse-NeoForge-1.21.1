package cn.or15.vstrade.trade;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoRuntimeSavedData;
import cn.or15.vstrade.cargo.CargoRemovalHelper;
import cn.or15.vstrade.currency.CurrencyService;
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
        CargoRuntimeSavedData runtimeData = CargoRuntimeSavedData.get(level);
        CargoRuntimeSavedData.Entry runtimeEntry = runtimeData.findByShipId(player.getUUID(), cargoBoxId);
        if (runtimeEntry == null) {
            return DeleteResult.failure(Component.translatable("message.cargoverse.shipping_terminal.delete.not_found"));
        }
        boolean invalid = runtimeEntry.isInvalid();

        CargoBoxSavedData cargoBoxes = CargoBoxSavedData.get(level);
        CargoBoxSavedData.CargoBoxEntry cargoBox = cargoBoxes == null ? null : cargoBoxes.get(cargoBoxId);
        int refund = invalid || cargoBox == null ? 0 : Math.max(0, cargoBox.purchasePrice() / 2);
        String refundItemId = cargoBox == null ? "" : safe(cargoBox.purchaseCurrencyId());
        if (refund > 0 && !CurrencyService.isValid(refundItemId)) {
            return DeleteResult.failure(Component.translatable("message.cargoverse.shipping_terminal.delete.invalid_refund_item", refundItemId));
        }

        if (!CargoRemovalHelper.remove(level, cargoBoxId)) {
            if (cargoBox == null || !"sable".equals(cargoBox.physicsProvider())) {
                return DeleteResult.failure(Component.translatable("message.cargoverse.shipping_terminal.delete.failed"));
            }
            // A dedicated server commonly unloads a distant Sable sublevel while its cargo entry remains visible.
            // Keep the physical metadata as a persistent deletion tombstone and finish removal when Sable loads it.
            cargoBoxes.queueRemoval(cargoBoxId);
        }

        clearSpawnerIfMatched(level, runtimeEntry);
        runtimeData.clearByShipId(player.getUUID(), cargoBoxId);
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

    private static void clearSpawnerIfMatched(ServerLevel level, CargoRuntimeSavedData.Entry runtimeEntry) {
        BlockPos pos = new BlockPos(runtimeEntry.spawnerX(), runtimeEntry.spawnerY(), runtimeEntry.spawnerZ());
        if (level.getBlockEntity(pos) instanceof CargoSpawnerBlockEntity spawner
            && spawner.getLastSpawnedShipId() == runtimeEntry.shipId()) {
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
