package cn.or15.vstrade.trade;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.blockentity.ShipIdentifierBlockEntity;
import cn.or15.vstrade.cargo.CargoAffixHelper;
import cn.or15.vstrade.ftb.FtbTaskLookup;
import cn.or15.vstrade.ftb.ShipTaskRuntimeSavedData;
import cn.or15.vstrade.ftb.TaskPanelTaskResolver;
import cn.or15.vstrade.ftb.task.ShipCargoSpawnTask;
import cn.or15.vstrade.menu.ShipIdentifierMenu;
import cn.or15.vstrade.mission.CargoSpawnHelper;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.Task;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class TradeBuybackHelper {
    private TradeBuybackHelper() {
    }

    public static List<ShipIdentifierMenu.BuybackPreviewEntry> buildPreviewEntries(ServerPlayer player, ShipIdentifierBlockEntity sensor) {
        if (player == null || sensor == null || !(player.level() instanceof ServerLevel level)) {
            return List.of();
        }

        if (TaskPanelTaskResolver.parseTaskIds(sensor.getTaskIdsRaw()).isEmpty()) {
            return List.of();
        }

        String buyTemplateId = safe(sensor.getBuyTemplateId());
        if (buyTemplateId.isBlank()) {
            return List.of();
        }

        TradeBuyTemplate template = TradeBuyTemplateReloadListener.INSTANCE.get(buyTemplateId);
        if (template == null) {
            return List.of();
        }

        TeamData teamData = ServerQuestFile.INSTANCE.getOrCreateTeamData(player);
        ShipTaskRuntimeSavedData runtimeData = ShipTaskRuntimeSavedData.get(level);

        List<ShipIdentifierMenu.BuybackPreviewEntry> out = new ArrayList<>();
        for (CandidateMatch match : findMatchingCandidates(level, sensor, teamData, runtimeData, template)) {
            out.add(new ShipIdentifierMenu.BuybackPreviewEntry(
                match.runtimeEntry().shipId(),
                match.definitionTask().getId(),
                previewTitle(match),
                buildPreviewSubtitle(level, sensor, match.definitionTask(), template, match.runtimeEntry())
            ));
        }
        return out;
    }

    public static boolean tryBuyback(ServerPlayer player, ShipIdentifierBlockEntity sensor) {
        return tryBuyback(player, sensor, -1L);
    }

    public static boolean tryBuyback(ServerPlayer player, ShipIdentifierBlockEntity sensor, long selectedShipId) {
        if (player == null || sensor == null || !(player.level() instanceof ServerLevel level)) {
            return false;
        }

        String buyTemplateId = safe(sensor.getBuyTemplateId());
        if (buyTemplateId.isBlank()) {
            player.sendSystemMessage(Component.literal("该收购点未配置收购模板ID"));
            return false;
        }

        TradeBuyTemplate template = TradeBuyTemplateReloadListener.INSTANCE.get(buyTemplateId);
        if (template == null) {
            player.sendSystemMessage(Component.literal("未找到收购模板: " + buyTemplateId));
            return false;
        }

        TeamData teamData = ServerQuestFile.INSTANCE.getOrCreateTeamData(player);
        ShipTaskRuntimeSavedData runtimeData = ShipTaskRuntimeSavedData.get(level);

        sensor.scanNearbyShips(level);
        sensor.markUpdated();

        CandidateMatch match = findSelectedCandidate(level, sensor, teamData, runtimeData, template, selectedShipId);
        if (match == null) {
            player.sendSystemMessage(Component.literal("附近没有符合收购模板的有效货柜"));
            return false;
        }

        if (match.runtimeEntry().isInvalid() && template.rejectInvalid()) {
            player.sendSystemMessage(Component.literal("该货柜已失效，收购点拒收(" + safe(match.runtimeEntry().invalidReason()) + ")"));
            return false;
        }

        int payout = computePayout(level, sensor, match.definitionTask(), template, match.runtimeEntry());
        String payoutItemId = resolvedPayoutItemId(match.definitionTask(), template);
        if (payout > 0 && payoutItemId.isBlank()) {
            player.sendSystemMessage(Component.literal("收购模板未配置有效的支付物品"));
            return false;
        }

        if (payout > 0) {
            Item payoutItem = resolveItem(payoutItemId);
            if (payoutItem == null) {
                player.sendSystemMessage(Component.literal("收购模板支付物品无效: " + payoutItemId));
                return false;
            }
            giveItems(player, payoutItem, payout);
        }

        CargoSpawnHelper.deleteShipById(level, match.runtimeEntry().shipId());
        clearSpawnerIfMatched(level, match.runtimeEntry());
        runtimeData.clearByShipId(teamData.getTeamId(), match.runtimeEntry().shipId());
        hardResetTask(teamData, match.definitionTask());
        teamData.clearCachedProgress();
        MarketEconomyHelper.recordSale(level, effectiveMarketId(sensor), match.runtimeEntry().cargoDefinitionId());

        String cargoName = safe(match.runtimeEntry().spawnedCargoName()).isBlank()
            ? safe(match.definitionTask().getCargoPresetId())
            : safe(match.runtimeEntry().spawnedCargoName());
        if (payout > 0) {
            player.sendSystemMessage(Component.literal("已出售货柜 " + cargoName + "，获得 " + payoutItemName(payoutItemId) + " x" + payout));
        } else {
            player.sendSystemMessage(Component.literal("已出售货柜 " + cargoName));
        }
        return true;
    }

    private static CandidateMatch findSelectedCandidate(ServerLevel level,
                                                        ShipIdentifierBlockEntity sensor,
                                                        TeamData teamData,
                                                        ShipTaskRuntimeSavedData runtimeData,
                                                        TradeBuyTemplate template,
                                                        long selectedShipId) {
        List<CandidateMatch> matches = findMatchingCandidates(level, sensor, teamData, runtimeData, template);
        if (selectedShipId > 0L) {
            for (CandidateMatch match : matches) {
                if (match.runtimeEntry().shipId() == selectedShipId) {
                    return match;
                }
            }
            return null;
        }
        return matches.isEmpty() ? null : matches.get(0);
    }

    private static List<CandidateMatch> findMatchingCandidates(ServerLevel level,
                                                               ShipIdentifierBlockEntity sensor,
                                                               TeamData teamData,
                                                               ShipTaskRuntimeSavedData runtimeData,
                                                               TradeBuyTemplate template) {
        Set<Long> configuredTaskIds = new LinkedHashSet<>(TaskPanelTaskResolver.parseTaskIds(sensor.getTaskIdsRaw()));
        if (configuredTaskIds.isEmpty()) {
            return List.of();
        }

        List<CandidateMatch> matches = new ArrayList<>();
        for (CompoundTag candidate : orderedCandidates(sensor)) {
            long shipId = candidate.getLong("ShipId");
            if (shipId <= 0L) {
                continue;
            }

            ShipTaskRuntimeSavedData.Entry runtimeEntry = runtimeData.findByShipId(teamData.getTeamId(), shipId);
            if (runtimeEntry == null) {
                continue;
            }

            ShipCargoSpawnTask definitionTask = resolveDefinitionTask(runtimeEntry);
            if (definitionTask == null) {
                continue;
            }

            if (!configuredTaskIds.contains(definitionTask.getId())) {
                continue;
            }

            if (!matchesTemplate(template, runtimeEntry, definitionTask)) {
                continue;
            }

            matches.add(new CandidateMatch(candidate.copy(), runtimeEntry, definitionTask));
        }
        return matches;
    }

    private static List<CompoundTag> orderedCandidates(ShipIdentifierBlockEntity sensor) {
        List<CompoundTag> ordered = new ArrayList<>();
        Set<Long> seenShipIds = new LinkedHashSet<>();

        CompoundTag primary = sensor.getPrimaryData();
        if (primary != null && !primary.isEmpty() && seenShipIds.add(primary.getLong("ShipId"))) {
            ordered.add(primary.copy());
        }

        for (CompoundTag candidate : sensor.getCandidates()) {
            if (candidate == null || candidate.isEmpty()) {
                continue;
            }
            long shipId = candidate.getLong("ShipId");
            if (shipId <= 0L || !seenShipIds.add(shipId)) {
                continue;
            }
            ordered.add(candidate.copy());
        }
        return ordered;
    }

    private static ShipCargoSpawnTask resolveDefinitionTask(ShipTaskRuntimeSavedData.Entry runtimeEntry) {
        Task task = FtbTaskLookup.findTaskById(runtimeEntry.taskId());
        if (task instanceof ShipCargoSpawnTask spawnTask) {
            return spawnTask;
        }

        for (Task candidate : FtbTaskLookup.getAllTasks()) {
            if (candidate instanceof ShipCargoSpawnTask spawnTask
                && safe(runtimeEntry.cargoDefinitionId()).equals(safe(spawnTask.getCargoDefinitionId()))
                && safe(runtimeEntry.cargoPresetId()).equals(safe(spawnTask.getCargoPresetId()))) {
                return spawnTask;
            }
        }
        return null;
    }

    private static boolean matchesTemplate(TradeBuyTemplate template,
                                           ShipTaskRuntimeSavedData.Entry runtimeEntry,
                                           ShipCargoSpawnTask definitionTask) {
        if (runtimeEntry.isInvalid() && template.rejectInvalid()) {
            return false;
        }

        Set<String> affixes = new LinkedHashSet<>(CargoAffixHelper.parseAffixIds(runtimeEntry.affixIdsRaw()));
        for (String required : template.requiredAffixes()) {
            if (!affixes.contains(required)) {
                return false;
            }
        }

        return definitionTask.getBuyBasePrice() >= 0;
    }

    private static int computePayout(ServerLevel level,
                                     ShipIdentifierBlockEntity sensor,
                                     ShipCargoSpawnTask definitionTask,
                                     TradeBuyTemplate template,
                                     ShipTaskRuntimeSavedData.Entry runtimeEntry) {
        double multiplier = template.priceMultiplier();
        for (String affixId : CargoAffixHelper.parseAffixIds(runtimeEntry.affixIdsRaw())) {
            Double bonus = template.bonusAffixes().get(affixId);
            if (bonus != null) {
                multiplier *= bonus;
            }
        }
        double marketMultiplier = level == null
            ? 1.0D
            : MarketEconomyHelper.currentSellModifier(level, effectiveMarketId(sensor), runtimeEntry.cargoDefinitionId());
        return Math.max(0, (int) Math.round(definitionTask.getBuyBasePrice() * multiplier * marketMultiplier) + template.priceOffset());
    }

    private static String buildPreviewSubtitle(ServerLevel level,
                                               ShipIdentifierBlockEntity sensor,
                                               ShipCargoSpawnTask definitionTask,
                                               TradeBuyTemplate template,
                                               ShipTaskRuntimeSavedData.Entry runtimeEntry) {
        double multiplier = template.priceMultiplier();
        for (String affixId : CargoAffixHelper.parseAffixIds(runtimeEntry.affixIdsRaw())) {
            Double bonus = template.bonusAffixes().get(affixId);
            if (bonus != null) {
                multiplier *= bonus;
            }
        }
        String marketId = effectiveMarketId(sensor);
        double currentMarketMultiplier = MarketEconomyHelper.currentSellModifier(level, marketId, runtimeEntry.cargoDefinitionId());
        double yesterdayMarketMultiplier = MarketEconomyHelper.yesterdaySellModifier(level, marketId, runtimeEntry.cargoDefinitionId());
        int currentPrice = Math.max(0, (int) Math.round(definitionTask.getBuyBasePrice() * multiplier * currentMarketMultiplier) + template.priceOffset());
        int yesterdayPrice = Math.max(0, (int) Math.round(definitionTask.getBuyBasePrice() * multiplier * yesterdayMarketMultiplier) + template.priceOffset());
        int deltaPercent = yesterdayPrice <= 0 ? 0 : MarketEconomyHelper.deltaPercent(currentPrice, yesterdayPrice);
        String subtitle = "当前收购价: " + payoutText(resolvedPayoutItemId(definitionTask, template), currentPrice)
            + "  较昨日:" + formatDelta(deltaPercent);
        if (runtimeEntry.isInvalid()) {
            String invalidReason = safe(runtimeEntry.invalidReason());
            subtitle += invalidReason.isBlank() ? "  已失效" : "  已失效(" + invalidReason + ")";
        }
        return subtitle;
    }

    private static String resolvedPayoutItemId(ShipCargoSpawnTask definitionTask, TradeBuyTemplate template) {
        if (!safe(template.paymentItemId()).isBlank()) {
            return safe(template.paymentItemId());
        }
        return safe(definitionTask.getBuyPaymentItemId());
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
        if (item == null || item == Items.AIR) {
            return null;
        }
        return item;
    }

    private static void giveItems(ServerPlayer player, Item item, int count) {
        int remaining = Math.max(0, count);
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

    private static void clearSpawnerIfMatched(ServerLevel level, ShipTaskRuntimeSavedData.Entry runtimeEntry) {
        BlockPos pos = new BlockPos(runtimeEntry.spawnerX(), runtimeEntry.spawnerY(), runtimeEntry.spawnerZ());
        if (level.getBlockEntity(pos) instanceof CargoSpawnerBlockEntity spawner
            && spawner.getLastSpawnedShipId() == runtimeEntry.shipId()) {
            spawner.clearLastSpawnedData("sold");
        }
    }

    private static String effectiveMarketId(ShipIdentifierBlockEntity sensor) {
        if (sensor == null) {
            return "";
        }
        String marketId = safe(sensor.getMarketId());
        return marketId.isBlank() ? sensor.pointKey() : marketId;
    }

    private static String payoutItemName(String itemId) {
        Item item = resolveItem(itemId);
        return item == null ? itemId : item.getDescription().getString();
    }

    private static String payoutText(String itemId, int count) {
        if (safe(itemId).isBlank() || count <= 0) {
            return "无回报";
        }
        Item item = resolveItem(itemId);
        return item == null ? itemId + " x" + count : item.getDescription().getString() + " x" + count;
    }

    private static String formatDelta(int deltaPercent) {
        if (deltaPercent > 0) {
            return "+" + deltaPercent + "%";
        }
        if (deltaPercent < 0) {
            return deltaPercent + "%";
        }
        return "0%";
    }

    private static String previewTitle(CandidateMatch match) {
        String cargoName = safe(match.runtimeEntry().spawnedCargoName());
        if (!cargoName.isBlank()) {
            return cargoName;
        }
        String title = match.definitionTask().getTitle().getString();
        if (!safe(title).isBlank()) {
            return title;
        }
        return safe(match.runtimeEntry().cargoDefinitionId());
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private static void hardResetTask(TeamData teamData, Task task) {
        teamData.resetProgress(task);
        teamData.setStarted(task.getId(), null);
        teamData.setCompleted(task.getId(), null);
    }

    private record CandidateMatch(
        CompoundTag candidate,
        ShipTaskRuntimeSavedData.Entry runtimeEntry,
        ShipCargoSpawnTask definitionTask
    ) {
    }
}
