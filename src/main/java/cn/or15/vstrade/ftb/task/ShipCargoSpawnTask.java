package cn.or15.vstrade.ftb.task;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.cargo.CargoAffixHelper;
import cn.or15.vstrade.cargo.CargoAffixReloadListener;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import cn.or15.vstrade.ftb.SkylandTaskTypes;
import cn.or15.vstrade.ship.CargoDefinitionSpawner;
import cn.or15.vstrade.trade.MarketEconomyHelper;
import cn.or15.vstrade.trade.TradeSellTemplate;
import cn.or15.vstrade.trade.TradeSellTemplateReloadListener;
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
            .setNameKey("ftbquests.task.vs_trade.ship_cargo_spawn.cargo_definition_id");
    }

    @Override
    public Component getAltTitle() {
        String suffix = this.cargoDefinitionId.isBlank() ? getCodeString() : this.cargoDefinitionId;
        MutableComponent title = Component.literal("货柜定义: " + suffix);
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
            player.sendSystemMessage(Component.literal("未找到当前出售终端数据"));
            return false;
        }

        CargoDefinition definition = definition();
        if (this.cargoDefinitionId.isBlank() || definition == null) {
            player.sendSystemMessage(Component.literal("未找到货柜定义: " + this.cargoDefinitionId));
            return false;
        }

        List<String> invalidAffixes = invalidAffixes(definition);
        if (!invalidAffixes.isEmpty()) {
            player.sendSystemMessage(Component.literal("未找到词条: " + String.join(", ", invalidAffixes)));
            return false;
        }

        if (requiresPayment(spawner, serverLevel) && paymentItem(spawner, serverLevel) == null) {
            player.sendSystemMessage(Component.literal("扣费物品 ID 无效: " + resolvedPaymentItemId(spawner)));
            return false;
        }
        if (!hasEnoughPaymentItems(player, spawner, serverLevel)) {
            player.sendSystemMessage(Component.literal("所需物品不足: " + paymentCostText(spawner, serverLevel)));
            return false;
        }

        ShipTaskRuntimeSavedData runtime = ShipTaskRuntimeSavedData.get(serverLevel);
        int ownedCount = runtime.countActiveByCargoDefinition(teamData.getTeamId(), this.cargoDefinitionId);
        if (ownedCount >= definition.maxOwned()) {
            player.sendSystemMessage(Component.literal("当前队伍已达到该货柜最大持有数量: " + definition.maxOwned()));
            return false;
        }

        String runtimeId = UUID.randomUUID().toString();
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
            player.sendSystemMessage(Component.literal("货柜生成失败: " + result.message()));
            return false;
        }

        runtime.put(
            teamData.getTeamId(),
            getId(),
            runtimeId,
            this.cargoDefinitionId,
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

        player.sendSystemMessage(Component.literal("已购买货柜: " + result.customName() + " (CargoBoxId=" + result.shipId() + ")"));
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
        return Component.literal("状态");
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
        tooltip.add(Component.literal(basePriceLineText()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(sellPriceLineText()).withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.literal("该任务只负责展示货柜定义状态").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.literal("请前往出售终端购买").withStyle(ChatFormatting.DARK_GRAY));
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
            if (definition.inlineAffix(affixId) == null && !CargoAffixReloadListener.INSTANCE.has(affixId)) {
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
        TradeSellTemplate template = resolvedSellTemplate(spawner);
        if (template != null && !safeString(template.paymentItemId()).isBlank()) {
            return safeString(template.paymentItemId());
        }
        return getPaymentItemId();
    }

    private int resolvedPrice(CargoSpawnerBlockEntity spawner, ServerLevel level) {
        TradeSellTemplate template = resolvedSellTemplate(spawner);
        double multiplier = template == null ? 1.0D : template.priceMultiplier();
        int offset = template == null ? 0 : template.priceOffset();
        double marketMultiplier = level == null ? 1.0D : MarketEconomyHelper.currentBuyModifier(level, effectiveMarketId(spawner), this.cargoDefinitionId);
        return Math.max(0, (int) Math.round(getBasePrice() * multiplier * marketMultiplier) + offset);
    }

    private TradeSellTemplate resolvedSellTemplate(CargoSpawnerBlockEntity spawner) {
        if (spawner == null || spawner.getSellTemplateId().isBlank()) {
            return null;
        }
        return TradeSellTemplateReloadListener.INSTANCE.get(spawner.getSellTemplateId());
    }

    private String paymentCostText(CargoSpawnerBlockEntity spawner, ServerLevel level) {
        if (!requiresPayment(spawner, level)) {
            return "免费";
        }
        Item item = paymentItem(spawner, level);
        if (item == null) {
            return resolvedPaymentItemId(spawner) + " x" + resolvedPrice(spawner, level);
        }
        return item.getDescription().getString() + " x" + resolvedPrice(spawner, level);
    }

    private String effectiveMarketId(CargoSpawnerBlockEntity spawner) {
        if (spawner == null) {
            return "";
        }
        String marketId = safeString(spawner.getMarketId());
        return marketId.isBlank() ? spawner.pointKey() : marketId;
    }

    private String basePriceLineText() {
        return priceLineText("基础买入价", getPaymentItemId(), getBasePrice(), "免费");
    }

    private String sellPriceLineText() {
        return priceLineText("基础卖出价", getBuyPaymentItemId(), getBuyBasePrice(), "无回收价");
    }

    private static String priceLineText(String label, String itemId, int price, String emptyText) {
        if (safeString(itemId).isBlank() || price <= 0) {
            return label + ": " + emptyText;
        }
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) {
            return label + ": " + itemId + " x" + price;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == Items.AIR) {
            return label + ": " + itemId + " x" + price;
        }
        return label + ": " + item.getDescription().getString() + " x" + price;
    }

    private CargoDefinition definition() {
        return this.cargoDefinitionId.isBlank() ? null : CargoDefinitionReloadListener.INSTANCE.get(this.cargoDefinitionId);
    }

    private static String safeString(String value) {
        return value == null ? "" : value.trim();
    }
}
