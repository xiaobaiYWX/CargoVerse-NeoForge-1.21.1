package cn.or15.vstrade.trade;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.cargo.CargoAffixHelper;
import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoRuntimeSavedData;
import cn.or15.vstrade.cargo.CargoInstanceSnapshot;
import cn.or15.vstrade.compat.FtbQuestCompat;
import cn.or15.vstrade.ship.CargoDefinitionSpawner;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.UUID;

public final class CargoPurchaseHelper {
    private CargoPurchaseHelper() {
    }

    public static PurchaseResult purchase(ServerPlayer player, CargoSpawnerBlockEntity spawner, String saleSlotKey) {
        if (player == null || spawner == null || !(player.level() instanceof ServerLevel level)) {
            return PurchaseResult.failure(Component.translatable("message.cargoverse.cargo_spawn.spawner_missing"));
        }
        if (safe(spawner.getTradePointId()).isBlank()) {
            return PurchaseResult.failure(Component.translatable("message.cargoverse.trade_point.unbound"));
        }

        String safeSaleSlotKey = safe(saleSlotKey);
        String safeCargoDefinitionId = spawner.displayedCargoDefinitionId(safeSaleSlotKey);
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(safeCargoDefinitionId);
        if (definition == null) {
            return PurchaseResult.failure(Component.translatable("message.cargoverse.cargo_spawn.definition_missing", safeCargoDefinitionId));
        }
        String cargoType = spawner.displayedCargoType(safeSaleSlotKey);
        CargoDefinition.CargoTypeVariant variant = definition.variant(cargoType);

        int licenseExperience = CargoShippingLicenseSavedData.get(level).getExperience(player.getUUID());
        String licenseLevel = CargoShippingLicense.progress(licenseExperience).currentLevel();
        if (!CargoShippingLicense.canPurchase(licenseLevel, definition.cargoLevel())) {
            return PurchaseResult.failure(Component.translatable(
                "message.cargoverse.purchase.license_locked",
                definition.cargoLevel(),
                licenseLevel
            ));
        }

        List<String> invalidAffixes = invalidAffixes(definition, cargoType);
        if (!invalidAffixes.isEmpty()) {
            return PurchaseResult.failure(Component.translatable("message.cargoverse.cargo_spawn.affix_missing", String.join(", ", invalidAffixes)));
        }

        UUID ownerId = player.getUUID();

        CargoRuntimeSavedData runtime = CargoRuntimeSavedData.get(level);
        if (runtime.countActiveByCargoDefinition(ownerId, safeCargoDefinitionId) >= definition.maxOwned()) {
            return PurchaseResult.failure(Component.translatable("message.cargoverse.cargo_spawn.max_owned_reached", definition.maxOwned()));
        }

        String paymentItemId = safe(definition.currencyId());
        int price = resolvedPrice(level, spawner, safeSaleSlotKey, safeCargoDefinitionId, definition);
        if (requiresPayment(paymentItemId, price) && resolveItem(paymentItemId) == null) {
            return PurchaseResult.failure(Component.translatable("message.cargoverse.cargo_spawn.invalid_payment_item", paymentItemId));
        }
        if (!hasEnoughPaymentItems(player, paymentItemId, price)) {
            return PurchaseResult.failure(Component.translatable("message.cargoverse.cargo_spawn.not_enough_payment", paymentCostText(paymentItemId, price)));
        }

        NonNullList<ItemStack> removedPayment = removePaymentItems(player, paymentItemId, price);
        String runtimeId = UUID.randomUUID().toString();
        CargoDefinitionSpawner.SpawnResult result = spawner.spawn(
            level,
            safeCargoDefinitionId,
            "",
            cargoType,
            runtimeId,
            ownerId.toString(),
            mergedAffixes(variant),
            new net.minecraft.core.BlockPos(spawner.getSpawnOffsetX(), spawner.getSpawnOffsetY(), spawner.getSpawnOffsetZ())
        );

        if (!result.success()) {
            refundItems(player, removedPayment);
            return PurchaseResult.failure(spawnFailureMessage(result.message()));
        }

        CargoBoxSavedData cargoBoxes = CargoBoxSavedData.get(level);
        if (cargoBoxes != null) {
            cargoBoxes.updatePurchasePrice(result.shipId(), paymentItemId, price);
        }

        long runtimeKey = runtimeKey(runtimeId);
        boolean hasIntegrity = !variant.affixes().isEmpty();
        double initialIntegrity = hasIntegrity ? definition.maxIntegrity() : 0.0D;
        runtime.put(
            ownerId,
            runtimeKey,
            runtimeId,
            safeCargoDefinitionId,
            definition.cargoLevel(),
            safeCargoDefinitionId,
            mergedAffixes(variant),
            result.shipId(),
            result.customName(),
            "active",
            "",
            level.getGameTime(),
            new CompoundTag(),
            initialIntegrity,
            initialIntegrity,
            CargoInstanceSnapshot.capture(definition, cargoType, result.mass(), paymentItemId, price),
            spawner.getBlockPos().getX(),
            spawner.getBlockPos().getY(),
            spawner.getBlockPos().getZ()
        );
        TradePointEconomyHelper.recordPurchase(level, effectiveTradePointId(spawner), safeCargoDefinitionId, cargoType, price);
        FtbQuestCompat.recordPurchase(player, safeCargoDefinitionId);

        return PurchaseResult.success(Component.translatable("message.cargoverse.cargo_spawn.purchased", result.customName(), result.shipId()));
    }

    private static Component spawnFailureMessage(String message) {
        if ("Cargo spawn area is occupied by a physics structure".equals(message)) {
            return Component.translatable("message.cargoverse.cargo_spawn.spawn_area_occupied");
        }
        return Component.translatable("message.cargoverse.cargo_spawn.spawn_failed", safe(message));
    }

    public record PurchaseResult(boolean success, Component message) {
        public static PurchaseResult success(Component message) {
            return new PurchaseResult(true, message == null ? Component.empty() : message);
        }

        public static PurchaseResult failure(Component message) {
            return new PurchaseResult(false, message == null ? Component.empty() : message);
        }
    }

    private static long runtimeKey(String runtimeId) {
        try {
            return UUID.fromString(runtimeId).getMostSignificantBits() & Long.MAX_VALUE;
        } catch (IllegalArgumentException ignored) {
            return Math.max(1L, runtimeId.hashCode() & 0x7FFFFFFFL);
        }
    }

    private static String mergedAffixes(CargoDefinition.CargoTypeVariant variant) {
        return CargoAffixHelper.serializeAffixIds(variant.affixes());
    }

    private static List<String> invalidAffixes(CargoDefinition definition, String cargoType) {
        return CargoAffixHelper.parseAffixIds(mergedAffixes(definition.variant(cargoType))).stream()
            .filter(affixId -> definition.inlineAffix(cargoType, affixId) == null)
            .toList();
    }

    private static int resolvedPrice(ServerLevel level, CargoSpawnerBlockEntity spawner, String saleSlotKey, String cargoDefinitionId, CargoDefinition definition) {
        String cargoType = spawner.displayedCargoType(saleSlotKey);
        double tradePointMultiplier = TradePointEconomyHelper.currentBuyModifier(level, effectiveTradePointId(spawner), cargoDefinitionId, cargoType);
        return Math.max(0, (int) Math.round(definition.variant(cargoType).baseBuyPrice() * tradePointMultiplier));
    }

    private static boolean requiresPayment(String paymentItemId, int price) {
        return !safe(paymentItemId).isBlank() && price > 0;
    }

    private static Item resolveItem(String itemId) {
        ResourceLocation id = ResourceLocation.tryParse(safe(itemId));
        if (id == null) {
            return null;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == null || item == Items.AIR ? null : item;
    }

    private static boolean hasEnoughPaymentItems(ServerPlayer player, String paymentItemId, int price) {
        if (!requiresPayment(paymentItemId, price)) {
            return true;
        }
        Item item = resolveItem(paymentItemId);
        return item != null && countItem(player.getInventory(), item) >= price;
    }

    private static NonNullList<ItemStack> removePaymentItems(ServerPlayer player, String paymentItemId, int price) {
        NonNullList<ItemStack> removed = NonNullList.create();
        if (!requiresPayment(paymentItemId, price)) {
            return removed;
        }
        Item item = resolveItem(paymentItemId);
        if (item == null) {
            return removed;
        }

        int remaining = price;
        remaining = removeFromList(player.getInventory().items, item, remaining, removed);
        if (remaining > 0) {
            remaining = removeFromList(player.getInventory().offhand, item, remaining, removed);
        }
        if (remaining > 0) {
            refundItems(player, removed);
            removed.clear();
        }
        return removed;
    }

    private static int removeFromList(List<ItemStack> stacks, Item item, int remaining, NonNullList<ItemStack> removed) {
        for (ItemStack stack : stacks) {
            if (remaining <= 0) {
                break;
            }
            if (!stack.is(item) || stack.isEmpty()) {
                continue;
            }
            int taken = Math.min(remaining, stack.getCount());
            removed.add(new ItemStack(item, taken));
            stack.shrink(taken);
            remaining -= taken;
        }
        return remaining;
    }

    private static int countItem(Inventory inventory, Item item) {
        int total = 0;
        for (ItemStack stack : inventory.items) {
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        for (ItemStack stack : inventory.offhand) {
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void refundItems(ServerPlayer player, NonNullList<ItemStack> removed) {
        for (ItemStack stack : removed) {
            if (stack.isEmpty()) {
                continue;
            }
            if (!player.getInventory().add(stack.copy())) {
                player.drop(stack.copy(), false);
            }
        }
    }

    private static String paymentCostText(String paymentItemId, int price) {
        Item item = resolveItem(paymentItemId);
        String name = item == null ? paymentItemId : item.getDescription().getString();
        return name + " x" + price;
    }

    private static String effectiveTradePointId(CargoSpawnerBlockEntity spawner) {
        String tradePointId = safe(spawner.getTradePointId());
        return tradePointId;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
