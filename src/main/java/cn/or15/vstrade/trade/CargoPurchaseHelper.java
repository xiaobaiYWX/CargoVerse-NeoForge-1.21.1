package cn.or15.vstrade.trade;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.cargo.CargoAffixHelper;
import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.ftb.FtbTaskLookup;
import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import cn.or15.vstrade.ftb.task.ShipCargoSpawnTask;
import cn.or15.vstrade.mission.CargoSpawnHelper;
import cn.or15.vstrade.ship.CargoDefinitionSpawner;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.Task;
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

    public static boolean purchase(ServerPlayer player, CargoSpawnerBlockEntity spawner, String cargoDefinitionId) {
        if (player == null || spawner == null || !(player.level() instanceof ServerLevel level)) {
            return false;
        }

        String safeCargoDefinitionId = safe(cargoDefinitionId);
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(safeCargoDefinitionId);
        if (definition == null) {
            player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.definition_missing", safeCargoDefinitionId));
            return false;
        }

        int licenseExperience = CargoShippingLicenseSavedData.get(level).getExperience(player.getUUID());
        String licenseLevel = CargoShippingLicense.progress(licenseExperience).currentLevel();
        if (!CargoShippingLicense.canPurchase(licenseLevel, definition.cargoLevel())) {
            player.sendSystemMessage(Component.translatable(
                "message.cargoverse.purchase.license_locked",
                definition.cargoLevel(),
                licenseLevel
            ));
            return false;
        }

        List<String> invalidAffixes = invalidAffixes(definition);
        if (!invalidAffixes.isEmpty()) {
            player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.affix_missing", String.join(", ", invalidAffixes)));
            return false;
        }

        TeamData teamData = ServerQuestFile.INSTANCE.getOrCreateTeamData(player);
        UUID ownerId = player.getUUID();

        ShipTaskRuntimeSavedData runtime = ShipTaskRuntimeSavedData.get(level);
        if (runtime.countActiveByCargoDefinition(ownerId, safeCargoDefinitionId) >= definition.maxOwned()) {
            player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.max_owned_reached", definition.maxOwned()));
            return false;
        }

        String paymentItemId = safe(definition.currencyId());
        int price = resolvedPrice(level, spawner, safeCargoDefinitionId, definition);
        if (requiresPayment(paymentItemId, price) && resolveItem(paymentItemId) == null) {
            player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.invalid_payment_item", paymentItemId));
            return false;
        }
        if (!hasEnoughPaymentItems(player, paymentItemId, price)) {
            player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.not_enough_payment", paymentCostText(paymentItemId, price)));
            return false;
        }

        NonNullList<ItemStack> removedPayment = removePaymentItems(player, paymentItemId, price);
        String runtimeId = UUID.randomUUID().toString();
        CargoDefinitionSpawner.SpawnResult result = spawner.spawn(
            level,
            safeCargoDefinitionId,
            "",
            definition.cargoType(),
            "",
            runtimeId,
            ownerId.toString(),
            mergedAffixes(definition),
            new net.minecraft.core.BlockPos(spawner.getSpawnOffsetX(), spawner.getSpawnOffsetY(), spawner.getSpawnOffsetZ())
        );

        if (!result.success()) {
            refundItems(player, removedPayment);
            player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.spawn_failed", result.message()));
            return false;
        }

        CargoBoxSavedData cargoBoxes = CargoBoxSavedData.get(level);
        if (cargoBoxes != null) {
            cargoBoxes.updatePurchasePrice(result.shipId(), paymentItemId, price);
        }

        long runtimeKey = runtimeKey(runtimeId);
        runtime.put(
            ownerId,
            runtimeKey,
            runtimeId,
            safeCargoDefinitionId,
            definition.cargoLevel(),
            safeCargoDefinitionId,
            mergedAffixes(definition),
            result.shipId(),
            result.customName(),
            "active",
            "",
            level.getGameTime(),
            new CompoundTag(),
            definition.maxIntegrity(),
            definition.maxIntegrity(),
            spawner.getBlockPos().getX(),
            spawner.getBlockPos().getY(),
            spawner.getBlockPos().getZ()
        );
        MarketEconomyHelper.recordPurchase(level, effectiveMarketId(spawner), safeCargoDefinitionId);
        if (teamData != null) {
            completeOptionalFtbTask(player, teamData, safeCargoDefinitionId);
        }

        player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.purchased", result.customName(), result.shipId()));
        return true;
    }

    private static void completeOptionalFtbTask(ServerPlayer player, TeamData teamData, String cargoDefinitionId) {
        for (Task task : FtbTaskLookup.getAllTasks()) {
            if (task instanceof ShipCargoSpawnTask spawnTask && cargoDefinitionId.equals(spawnTask.getCargoDefinitionId())) {
                ServerQuestFile.INSTANCE.withPlayerContext(player, () -> teamData.setProgress(spawnTask, 1L));
            }
        }
        teamData.clearCachedProgress();
    }

    private static long runtimeKey(String runtimeId) {
        try {
            return UUID.fromString(runtimeId).getMostSignificantBits() & Long.MAX_VALUE;
        } catch (IllegalArgumentException ignored) {
            return Math.max(1L, runtimeId.hashCode() & 0x7FFFFFFFL);
        }
    }

    private static String mergedAffixes(CargoDefinition definition) {
        return CargoAffixHelper.serializeAffixIds(definition.affixes());
    }

    private static List<String> invalidAffixes(CargoDefinition definition) {
        return CargoAffixHelper.parseAffixIds(mergedAffixes(definition)).stream()
            .filter(affixId -> definition.inlineAffix(affixId) == null)
            .toList();
    }

    private static int resolvedPrice(ServerLevel level, CargoSpawnerBlockEntity spawner, String cargoDefinitionId, CargoDefinition definition) {
        double multiplier = CargoTypePriceMultipliers.multiplierFor(spawner.getSellTypeMultipliersRaw(), definition.cargoType());
        double marketMultiplier = MarketEconomyHelper.currentBuyModifier(level, effectiveMarketId(spawner), cargoDefinitionId);
        return Math.max(0, (int) Math.round(definition.baseBuyPrice() * multiplier * marketMultiplier));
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

    private static String effectiveMarketId(CargoSpawnerBlockEntity spawner) {
        String marketId = safe(spawner.getMarketId());
        return marketId.isBlank() ? spawner.pointKey() : marketId;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
