package cn.or15.vstrade.trade;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoRuntimeSavedData;
import cn.or15.vstrade.cargo.CargoRemovalHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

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
        if (refund > 0 && resolveItem(refundItemId) == null) {
            return DeleteResult.failure(Component.translatable("message.cargoverse.shipping_terminal.delete.invalid_refund_item", refundItemId));
        }

        if (!CargoRemovalHelper.remove(level, cargoBoxId)) {
            return DeleteResult.failure(Component.translatable("message.cargoverse.shipping_terminal.delete.failed"));
        }

        clearSpawnerIfMatched(level, runtimeEntry);
        runtimeData.clearByShipId(player.getUUID(), cargoBoxId);
        if (refund > 0) {
            giveItems(player, resolveItem(refundItemId), refund);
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

    private static Item resolveItem(String itemId) {
        if (safe(itemId).isBlank()) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) {
            return null;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == null || item == Items.AIR ? null : item;
    }

    private static void giveItems(ServerPlayer player, Item item, int count) {
        if (item == null || count <= 0) {
            return;
        }
        int remaining = count;
        while (remaining > 0) {
            int stackSize = Math.min(remaining, new ItemStack(item).getMaxStackSize());
            ItemStack stack = new ItemStack(item, stackSize);
            boolean inserted = player.getInventory().add(stack);
            if (!inserted || !stack.isEmpty()) {
                player.drop(stack.copy(), false);
            }
            remaining -= stackSize;
        }
    }

    private static String payoutItemName(String itemId) {
        Item item = resolveItem(itemId);
        return item == null ? itemId : item.getDescription().getString();
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
