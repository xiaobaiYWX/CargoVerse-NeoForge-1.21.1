package cn.or15.vstrade.ftb.task;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.cargo.CargoAffixHelper;
import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import cn.or15.vstrade.ftb.SkylandTaskTypes;
import cn.or15.vstrade.ship.CargoDefinitionSpawner;
import cn.or15.vstrade.trade.CargoTypePriceMultipliers;
import cn.or15.vstrade.trade.MarketEconomyHelper;
import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.AbstractBooleanTask;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ShipCargoSpawnTask extends AbstractBooleanTask {
    private String cargoDefinitionId = "";

    public ShipCargoSpawnTask(long id, Quest quest) {
        super(id, quest);
    }

    @Override
    public TaskType getType() {
        return SkylandTaskTypes.SHIP_CARGO_SPAWN;
    }

    @Override
    public void writeData(CompoundTag tag, HolderLookup.Provider provider) {
        super.writeData(tag, provider);
        tag.putString("CargoDefinitionId", this.cargoDefinitionId);
    }

    @Override
    public void readData(CompoundTag tag, HolderLookup.Provider provider) {
        super.readData(tag, provider);
        this.cargoDefinitionId = safeString(tag.getString("CargoDefinitionId"));
    }

    @Override
    public void writeNetData(RegistryFriendlyByteBuf buffer) {
        super.writeNetData(buffer);
        buffer.writeUtf(this.cargoDefinitionId);
    }

    @Override
    public void readNetData(RegistryFriendlyByteBuf buffer) {
        super.readNetData(buffer);
        this.cargoDefinitionId = safeString(buffer.readUtf(32767));
    }

    @Override
    public void fillConfigGroup(ConfigGroup config) {
        super.fillConfigGroup(config);
        config.addString("cargo_definition_id", this.cargoDefinitionId, value -> this.cargoDefinitionId = safeString(value), "")
            .setNameKey("ftbquests.task.cargoverse.ship_cargo_spawn.cargo_definition_id");
    }

    @Override
    public Component getAltTitle() {
        String suffix = this.cargoDefinitionId.isBlank() ? getCodeString() : this.cargoDefinitionId;
        MutableComponent title = Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.title", suffix);
        title.append(Component.literal("\n"));
        title.append(Component.literal(basePriceLineText()).withStyle(ChatFormatting.GRAY));
        title.append(Component.literal("\n"));
        title.append(Component.literal(sellPriceLineText()).withStyle(ChatFormatting.DARK_AQUA));
        return title;
    }

    @Override
    public boolean canSubmit(TeamData teamData, ServerPlayer player) {
        return false;
    }

    @Override
    public void submitTask(TeamData teamData, ServerPlayer player, ItemStack stack) {
        // Status-only task. Purchases happen through cargo spawner terminals.
    }

    public boolean purchaseFromSpawner(TeamData teamData, ServerPlayer player, CargoSpawnerBlockEntity spawner) {
        if (player == null || !(player.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (spawner == null) {
            player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.spawner_missing"));
            return false;
        }

        CargoDefinition definition = definition();
        if (this.cargoDefinitionId.isBlank() || definition == null) {
            player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.definition_missing", this.cargoDefinitionId));
            return false;
        }

        List<String> invalidAffixes = invalidAffixes(definition);
        if (!invalidAffixes.isEmpty()) {
            player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.affix_missing", String.join(", ", invalidAffixes)));
            return false;
        }

        if (requiresPayment(spawner, serverLevel) && paymentItem(spawner, serverLevel) == null) {
            player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.invalid_payment_item", resolvedPaymentItemId(spawner)));
            return false;
        }
        if (!hasEnoughPaymentItems(player, spawner, serverLevel)) {
            player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.not_enough_payment", paymentCostText(spawner, serverLevel)));
            return false;
        }

        ShipTaskRuntimeSavedData runtime = ShipTaskRuntimeSavedData.get(serverLevel);
        int ownedCount = runtime.countActiveByCargoDefinition(teamData.getTeamId(), this.cargoDefinitionId);
        if (ownedCount >= definition.maxOwned()) {
            player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.max_owned_reached", definition.maxOwned()));
            return false;
        }

        String runtimeId = UUID.randomUUID().toString();
        String purchaseCurrencyId = resolvedPaymentItemId(spawner);
        int purchasePrice = resolvedPrice(spawner, serverLevel);
        NonNullList<ItemStack> removedPayment = removePaymentItems(player, spawner, serverLevel);

        CargoDefinitionSpawner.SpawnResult result = spawner.spawn(
            serverLevel,
            this.cargoDefinitionId,
            "",
            definition.cargoType(),
            "",
            runtimeId,
            teamData.getTeamId().toString(),
            mergedAffixes(definition),
            new net.minecraft.core.BlockPos(spawner.getSpawnOffsetX(), spawner.getSpawnOffsetY(), spawner.getSpawnOffsetZ())
        );

        if (!result.success()) {
            refundItems(player, removedPayment);
            player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.spawn_failed", result.message()));
            return false;
        }

        CargoBoxSavedData cargoBoxes = CargoBoxSavedData.get(serverLevel);
        if (cargoBoxes != null) {
            cargoBoxes.updatePurchasePrice(result.shipId(), purchaseCurrencyId, purchasePrice);
        }

        runtime.put(
            teamData.getTeamId(),
            getId(),
            runtimeId,
            this.cargoDefinitionId,
            definition.cargoLevel(),
            this.cargoDefinitionId,
            mergedAffixes(definition),
            result.shipId(),
            result.customName(),
            "active",
            "",
            serverLevel.getGameTime(),
            new CompoundTag(),
            definition.maxIntegrity(),
            definition.maxIntegrity(),
            spawner.getBlockPos().getX(),
            spawner.getBlockPos().getY(),
            spawner.getBlockPos().getZ()
        );
        MarketEconomyHelper.recordPurchase(serverLevel, effectiveMarketId(spawner), this.cargoDefinitionId);

        player.sendSystemMessage(Component.translatable("message.cargoverse.cargo_spawn.purchased", result.customName(), result.shipId()));
        teamData.setProgress(this, 1L);
        teamData.clearCachedProgress();
        return true;
    }

    @Override
    public boolean checkOnLogin() {
        return false;
    }

    @Override
    public int autoSubmitOnPlayerTick() {
        return 0;
    }

    @Override
    public MutableComponent getButtonText() {
        return Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.button.status");
    }

    @Override
    public boolean hideProgressNumbers() {
        return true;
    }

    @Override
    public boolean consumesResources() {
        return false;
    }

    @Override
    public void addMouseOverText(TooltipList tooltip, TeamData teamData) {
        super.addMouseOverText(tooltip, teamData);
        tooltip.add(Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.level", getCargoLevel()).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal(basePriceLineText()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(sellPriceLineText()).withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.tooltip.status_only").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.tooltip.buy_at_terminal").withStyle(ChatFormatting.DARK_GRAY));
    }

    public String getCargoDefinitionId() {
        return cargoDefinitionId;
    }

    public String getCargoPresetId() {
        return cargoDefinitionId;
    }

    public String getCargoAffixes() {
        CargoDefinition definition = definition();
        return definition == null ? "" : mergedAffixes(definition);
    }

    public String getPaymentItemId() {
        CargoDefinition definition = definition();
        return definition == null ? "" : safeString(definition.currencyId());
    }

    public int getPaymentItemCount() {
        return getBasePrice();
    }

    public int getBasePrice() {
        CargoDefinition definition = definition();
        return definition == null ? 0 : definition.baseBuyPrice();
    }

    public String getCargoType() {
        CargoDefinition definition = definition();
        return definition == null ? "" : safeString(definition.cargoType());
    }

    public String getCargoLevel() {
        CargoDefinition definition = definition();
        return definition == null ? "M" : safeString(definition.cargoLevel());
    }

    public String getBuyPaymentItemId() {
        return getPaymentItemId();
    }

    public int getBuyBasePrice() {
        CargoDefinition definition = definition();
        return definition == null ? 0 : definition.baseSellPrice();
    }

    private String mergedAffixes(CargoDefinition definition) {
        return CargoAffixHelper.serializeAffixIds(definition.affixes());
    }

    private List<String> invalidAffixes(CargoDefinition definition) {
        List<String> invalid = new ArrayList<>();
        for (String affixId : CargoAffixHelper.parseAffixIds(mergedAffixes(definition))) {
            if (definition.inlineAffix(affixId) == null) {
                invalid.add(affixId);
            }
        }
        return invalid;
    }

    private boolean requiresPayment(CargoSpawnerBlockEntity spawner, ServerLevel level) {
        return !resolvedPaymentItemId(spawner).isBlank() && resolvedPrice(spawner, level) > 0;
    }

    private Item paymentItem(CargoSpawnerBlockEntity spawner, ServerLevel level) {
        if (!requiresPayment(spawner, level)) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(resolvedPaymentItemId(spawner));
        if (id == null) {
            return null;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == null || item == Items.AIR ? null : item;
    }

    private boolean hasEnoughPaymentItems(ServerPlayer player, CargoSpawnerBlockEntity spawner, ServerLevel level) {
        if (!requiresPayment(spawner, level)) {
            return true;
        }
        Item item = paymentItem(spawner, level);
        if (item == null) {
            return false;
        }
        return countItem(player.getInventory(), item) >= resolvedPrice(spawner, level);
    }

    private NonNullList<ItemStack> removePaymentItems(ServerPlayer player, CargoSpawnerBlockEntity spawner, ServerLevel level) {
        NonNullList<ItemStack> removed = NonNullList.create();
        if (!requiresPayment(spawner, level)) {
            return removed;
        }
        Item item = paymentItem(spawner, level);
        if (item == null) {
            return removed;
        }

        int remaining = resolvedPrice(spawner, level);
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

    private String resolvedPaymentItemId(CargoSpawnerBlockEntity spawner) {
        return getPaymentItemId();
    }

    private int resolvedPrice(CargoSpawnerBlockEntity spawner, ServerLevel level) {
        double multiplier = CargoTypePriceMultipliers.multiplierFor(
            spawner == null ? "" : spawner.getSellTypeMultipliersRaw(),
            getCargoType()
        );
        double marketMultiplier = level == null ? 1.0D : MarketEconomyHelper.currentBuyModifier(level, effectiveMarketId(spawner), this.cargoDefinitionId);
        return Math.max(0, (int) Math.round(getBasePrice() * multiplier * marketMultiplier));
    }

    private String paymentCostText(CargoSpawnerBlockEntity spawner, ServerLevel level) {
        if (!requiresPayment(spawner, level)) {
            return Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.price.free").getString();
        }
        Item item = paymentItem(spawner, level);
        if (item == null) {
            return Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.price.item_count", resolvedPaymentItemId(spawner), resolvedPrice(spawner, level)).getString();
        }
        return Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.price.item_count", item.getDescription().getString(), resolvedPrice(spawner, level)).getString();
    }

    private String effectiveMarketId(CargoSpawnerBlockEntity spawner) {
        if (spawner == null) {
            return "";
        }
        String marketId = safeString(spawner.getMarketId());
        return marketId.isBlank() ? spawner.pointKey() : marketId;
    }

    private String basePriceLineText() {
        return priceLineText(
            "ftbquests.task.cargoverse.ship_cargo_spawn.price.base_buy",
            getPaymentItemId(),
            getBasePrice(),
            "ftbquests.task.cargoverse.ship_cargo_spawn.price.free"
        );
    }

    private String sellPriceLineText() {
        return priceLineText(
            "ftbquests.task.cargoverse.ship_cargo_spawn.price.base_sell",
            getBuyPaymentItemId(),
            getBuyBasePrice(),
            "ftbquests.task.cargoverse.ship_cargo_spawn.price.no_buyback"
        );
    }

    private static String priceLineText(String labelKey, String itemId, int price, String emptyKey) {
        String label = Component.translatable(labelKey).getString();
        if (safeString(itemId).isBlank() || price <= 0) {
            return Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.price.line", label, Component.translatable(emptyKey).getString()).getString();
        }
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) {
            return Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.price.line", label, Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.price.item_count", itemId, price).getString()).getString();
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == Items.AIR) {
            return Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.price.line", label, Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.price.item_count", itemId, price).getString()).getString();
        }
        return Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.price.line", label, Component.translatable("ftbquests.task.cargoverse.ship_cargo_spawn.price.item_count", item.getDescription().getString(), price).getString()).getString();
    }

    private CargoDefinition definition() {
        return this.cargoDefinitionId.isBlank() ? null : CargoDefinitionReloadListener.INSTANCE.get(this.cargoDefinitionId);
    }

    private static String safeString(String value) {
        return value == null ? "" : value.trim();
    }
}

