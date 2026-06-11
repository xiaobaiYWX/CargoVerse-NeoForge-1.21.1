package cn.or15.vstrade.ftb.task;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.cargo.CargoAffixHelper;
import cn.or15.vstrade.cargo.CargoAffixReloadListener;
import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import cn.or15.vstrade.ftb.SkylandTaskTypes;
import cn.or15.vstrade.ship.ShipPresetReloadListener;
import cn.or15.vstrade.ship.ShipPresetSpawner;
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
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ShipCargoSpawnTask extends AbstractBooleanTask {
    private String cargoDefinitionId = "";
    private String cargoPresetId = "";
    private String cargoAffixes = "";
    private String paymentItemId = "";
    private int basePrice = 0;
    private String buyPaymentItemId = "";
    private int buyBasePrice = 0;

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
        tag.putString("CargoPresetId", this.cargoPresetId);
        tag.putString("CargoAffixes", this.cargoAffixes);
        tag.putString("PaymentItemId", this.paymentItemId);
        tag.putInt("BasePrice", this.basePrice);
        tag.putInt("Price", this.basePrice);
        tag.putString("BuyPaymentItemId", this.buyPaymentItemId);
        tag.putInt("BuyBasePrice", this.buyBasePrice);
    }

    @Override
    public void readData(CompoundTag tag, HolderLookup.Provider provider) {
        super.readData(tag, provider);
        this.cargoDefinitionId = safeString(tag.getString("CargoDefinitionId"));
        this.cargoPresetId = safeString(tag.getString("CargoPresetId"));
        this.cargoAffixes = safeString(tag.getString("CargoAffixes"));
        this.paymentItemId = safeString(tag.getString("PaymentItemId"));
        this.basePrice = Math.max(0, tag.contains("BasePrice") ? tag.getInt("BasePrice") : tag.getInt("Price"));
        this.buyPaymentItemId = firstNonBlank(
            safeString(tag.getString("BuyPaymentItemId")),
            this.paymentItemId
        );
        this.buyBasePrice = Math.max(0, tag.contains("BuyBasePrice") ? tag.getInt("BuyBasePrice") : this.basePrice);
    }

    @Override
    public void writeNetData(RegistryFriendlyByteBuf buffer) {
        super.writeNetData(buffer);
        buffer.writeUtf(this.cargoDefinitionId);
        buffer.writeUtf(this.cargoPresetId);
        buffer.writeUtf(this.cargoAffixes);
        buffer.writeUtf(this.paymentItemId);
        buffer.writeInt(this.basePrice);
        buffer.writeUtf(this.buyPaymentItemId);
        buffer.writeInt(this.buyBasePrice);
    }

    @Override
    public void readNetData(RegistryFriendlyByteBuf buffer) {
        super.readNetData(buffer);
        this.cargoDefinitionId = safeString(buffer.readUtf(32767));
        this.cargoPresetId = safeString(buffer.readUtf(32767));
        this.cargoAffixes = safeString(buffer.readUtf(32767));
        this.paymentItemId = safeString(buffer.readUtf(32767));
        this.basePrice = Math.max(0, buffer.readInt());
        this.buyPaymentItemId = safeString(buffer.readUtf(32767));
        this.buyBasePrice = Math.max(0, buffer.readInt());
    }

    @Override
    public void fillConfigGroup(ConfigGroup config) {
        super.fillConfigGroup(config);
        config.addString("cargo_definition_id", this.cargoDefinitionId, value -> this.cargoDefinitionId = safeString(value), "")
            .setNameKey("ftbquests.task.vs_trade.ship_cargo_spawn.cargo_definition_id");
        config.addString("cargo_preset_id", this.cargoPresetId, value -> this.cargoPresetId = safeString(value), "")
            .setNameKey("ftbquests.task.vs_trade.ship_cargo_spawn.cargo_preset_id");
        config.addString("cargo_affixes", this.cargoAffixes, value -> this.cargoAffixes = safeString(value), "")
            .setNameKey("ftbquests.task.vs_trade.ship_cargo_spawn.cargo_affixes");
        config.addString("payment_item_id", this.paymentItemId, value -> this.paymentItemId = safeString(value), "")
            .setNameKey("ftbquests.task.vs_trade.ship_cargo_spawn.payment_item_id");
        config.addInt("base_price", this.basePrice, value -> this.basePrice = Math.max(0, value), 0, 0, Integer.MAX_VALUE)
            .setNameKey("ftbquests.task.vs_trade.ship_cargo_spawn.base_price");
        config.addString("buy_payment_item_id", this.buyPaymentItemId, value -> this.buyPaymentItemId = safeString(value), "")
            .setNameKey("ftbquests.task.vs_trade.ship_cargo_spawn.buy_payment_item_id");
        config.addInt("buy_base_price", this.buyBasePrice, value -> this.buyBasePrice = Math.max(0, value), 0, 0, Integer.MAX_VALUE)
            .setNameKey("ftbquests.task.vs_trade.ship_cargo_spawn.buy_base_price");
    }

    @Override
    public Component getAltTitle() {
        String suffix = firstNonBlank(this.cargoDefinitionId, this.cargoPresetId, getCodeString());
        MutableComponent title = Component.literal("货柜定义: " + suffix);
        title.append(Component.literal("\n"));
        title.append(Component.literal(basePriceLineText()).withStyle(ChatFormatting.GRAY));
        title.append(Component.literal("\n"));
        title.append(Component.literal(buyBasePriceLineText()).withStyle(ChatFormatting.DARK_AQUA));
        return title;
    }

    @Override
    public boolean canSubmit(TeamData teamData, ServerPlayer player) {
        return false;
    }

    @Override
    public void submitTask(TeamData teamData, ServerPlayer player, ItemStack stack) {
        // Intentionally no-op: this task is now only a status indicator for whether
        // the corresponding cargo definition is currently generated for the team.
    }

    public boolean purchaseFromSpawner(TeamData teamData, ServerPlayer player, CargoSpawnerBlockEntity spawner) {
        if (player == null || !(player.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (spawner == null) {
            player.sendSystemMessage(Component.literal("未找到当前出售点数据"));
            return false;
        }
        if (this.cargoDefinitionId.isBlank() || this.cargoPresetId.isBlank()) {
            player.sendSystemMessage(Component.literal("货柜定义ID、货柜预制ID不能为空"));
            return false;
        }

        List<String> invalidAffixes = invalidAffixes();
        if (!invalidAffixes.isEmpty()) {
            player.sendSystemMessage(Component.literal("未找到词条: " + String.join(", ", invalidAffixes)));
            return false;
        }

        if (requiresPayment(spawner, serverLevel) && paymentItem(spawner, serverLevel) == null) {
            player.sendSystemMessage(Component.literal("扣费物品ID无效: " + resolvedPaymentItemId(spawner)));
            return false;
        }
        if (!hasEnoughPaymentItems(player, spawner, serverLevel)) {
            player.sendSystemMessage(Component.literal("所需物品不足: " + paymentCostText(spawner, serverLevel)));
            return false;
        }

        ShipTaskRuntimeSavedData runtime = ShipTaskRuntimeSavedData.get(serverLevel);
        var existingRuntime = runtime.findByCargoDefinition(teamData.getTeamId(), this.cargoDefinitionId);
        if (existingRuntime != null) {
            if (existingRuntime.isActive() && existingRuntime.shipId() > 0L) {
                player.sendSystemMessage(Component.literal("当前队伍已有未完成的同货柜定义货柜，请先交付或重置"));
                return false;
            }
            runtime.clearByCargoDefinition(teamData.getTeamId(), this.cargoDefinitionId);
        }

        String runtimeId = UUID.randomUUID().toString();
        NonNullList<ItemStack> removedPayment = removePaymentItems(player, spawner, serverLevel);

        ShipPresetSpawner.SpawnResult result = spawner.spawn(
            serverLevel,
            this.cargoPresetId,
            "",
            "",
            "",
            runtimeId,
            teamData.getTeamId().toString(),
            mergedAffixes(),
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
            this.cargoPresetId,
            mergedAffixes(),
            result.shipId(),
            result.customName(),
            "active",
            "",
            serverLevel.getGameTime(),
            new CompoundTag(),
            spawner.getBlockPos().getX(),
            spawner.getBlockPos().getY(),
            spawner.getBlockPos().getZ()
        );
        MarketEconomyHelper.recordPurchase(serverLevel, effectiveMarketId(spawner), this.cargoDefinitionId);

        player.sendSystemMessage(Component.literal("已购买货柜: " + result.customName() + " (ShipId=" + result.shipId() + ")"));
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
        tooltip.add(Component.literal(buyBasePriceLineText()).withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.literal("该任务仅用于显示该货柜定义当前是否已被生成").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.literal("请前往出售点进行购买").withStyle(ChatFormatting.DARK_GRAY));
    }

    public String getCargoDefinitionId() {
        return cargoDefinitionId;
    }

    public String getCargoPresetId() {
        return cargoPresetId;
    }

    public String getCargoAffixes() {
        return cargoAffixes;
    }

    public String getPaymentItemId() {
        return paymentItemId;
    }

    public int getPaymentItemCount() {
        return basePrice;
    }

    public int getBasePrice() {
        return basePrice;
    }

    public String getBuyPaymentItemId() {
        return buyPaymentItemId;
    }

    public int getBuyBasePrice() {
        return buyBasePrice;
    }

    private String mergedAffixes() {
        var preset = ShipPresetReloadListener.INSTANCE.get(this.cargoPresetId);
        String presetAffixes = preset == null ? "" : CargoAffixHelper.serializeAffixIds(preset.affixes());
        return CargoAffixHelper.mergeAffixIds(presetAffixes, this.cargoAffixes);
    }

    private List<String> invalidAffixes() {
        List<String> invalid = new ArrayList<>();
        for (String affixId : CargoAffixHelper.parseAffixIds(mergedAffixes())) {
            if (!CargoAffixReloadListener.INSTANCE.has(affixId)) {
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
        return this.paymentItemId;
    }

    private int resolvedPrice(CargoSpawnerBlockEntity spawner, ServerLevel level) {
        TradeSellTemplate template = resolvedSellTemplate(spawner);
        double multiplier = template == null ? 1.0D : template.priceMultiplier();
        int offset = template == null ? 0 : template.priceOffset();
        double marketMultiplier = level == null ? 1.0D : MarketEconomyHelper.currentBuyModifier(level, effectiveMarketId(spawner), this.cargoDefinitionId);
        return Math.max(0, (int) Math.round(this.basePrice * multiplier * marketMultiplier) + offset);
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
        if (this.paymentItemId.isBlank() || this.basePrice <= 0) {
            return "基础售价: 免费";
        }
        ResourceLocation id = ResourceLocation.tryParse(this.paymentItemId);
        if (id == null) {
            return "基础售价: " + this.paymentItemId + " x" + this.basePrice;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == Items.AIR) {
            return "基础售价: " + this.paymentItemId + " x" + this.basePrice;
        }
        return "基础售价: " + item.getDescription().getString() + " x" + this.basePrice;
    }

    private String buyBasePriceLineText() {
        if (this.buyPaymentItemId.isBlank() || this.buyBasePrice <= 0) {
            return "基础收购价: 免费";
        }
        ResourceLocation id = ResourceLocation.tryParse(this.buyPaymentItemId);
        if (id == null) {
            return "基础收购价: " + this.buyPaymentItemId + " x" + this.buyBasePrice;
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == Items.AIR) {
            return "基础收购价: " + this.buyPaymentItemId + " x" + this.buyBasePrice;
        }
        return "基础收购价: " + item.getDescription().getString() + " x" + this.buyBasePrice;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private static String safeString(String value) {
        return value == null ? "" : value.trim();
    }
}

