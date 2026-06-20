package cn.or15.vstrade.ftb;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.ftb.task.ShipCargoSpawnTask;
import cn.or15.vstrade.mission.CargoSpawnHelper;
import cn.or15.vstrade.menu.CargoStructurePreviewSnapshot;
import cn.or15.vstrade.trade.CargoTypePriceMultipliers;
import cn.or15.vstrade.trade.MarketEconomyHelper;
import dev.ftb.mods.ftbquests.client.ClientQuestFile;
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.task.Task;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class TaskPanelTaskResolver {
    private TaskPanelTaskResolver() {
    }

    public static List<String> tokenizeTaskIds(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null || raw.isBlank()) {
            return out;
        }
        for (String token : raw.split("[,\\s]+")) {
            String trimmed = token.trim();
            if (!trimmed.isBlank()) {
                out.add(trimmed);
            }
        }
        return out;
    }

    public static List<Long> parseTaskIds(String raw) {
        Set<Long> out = new LinkedHashSet<>();
        for (String token : tokenizeTaskIds(raw)) {
            long parsed = parseTaskId(token);
            if (parsed > 0L) {
                out.add(parsed);
            }
        }
        return new ArrayList<>(out);
    }

    public static List<Long> parseCargoSpawnTaskIdsFromDefinitionIdsForClient(String raw) {
        Set<Long> out = new LinkedHashSet<>();
        for (String token : tokenizeTaskIds(raw)) {
            for (Task task : getAllClientTasks()) {
                if (task instanceof ShipCargoSpawnTask spawnTask && token.equalsIgnoreCase(spawnTask.getCargoDefinitionId())) {
                    out.add(task.getId());
                }
            }
        }
        return new ArrayList<>(out);
    }

    public static String serializeTaskIds(List<Long> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            return "";
        }

        List<String> parts = new ArrayList<>(taskIds.size());
        for (Long taskId : taskIds) {
            if (taskId != null && taskId > 0L) {
                parts.add(Long.toString(taskId));
            }
        }
        return String.join(", ", parts);
    }

    public static List<String> parseCargoDefinitionIds(String raw) {
        Set<String> out = new LinkedHashSet<>();
        for (String token : tokenizeTaskIds(raw)) {
            ResourceLocation id = ResourceLocation.tryParse(token);
            if (id != null && CargoDefinitionReloadListener.INSTANCE.has(id.toString())) {
                out.add(id.toString());
            }
        }
        return new ArrayList<>(out);
    }

    public static String serializeCargoDefinitionIds(List<String> cargoDefinitionIds) {
        if (cargoDefinitionIds == null || cargoDefinitionIds.isEmpty()) {
            return "";
        }

        List<String> parts = new ArrayList<>();
        for (String cargoDefinitionId : cargoDefinitionIds) {
            ResourceLocation id = ResourceLocation.tryParse(cargoDefinitionId);
            if (id != null) {
                parts.add(id.toString());
            }
        }
        return String.join(", ", parts);
    }

    public static Map<String, Integer> parseCargoDefinitionWeights(String raw) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            return out;
        }
        for (String token : raw.split("[,\\n\\r]+")) {
            String trimmed = token.trim();
            if (trimmed.isBlank()) {
                continue;
            }
            String[] parts = trimmed.split("[=]", 2);
            if (parts.length != 2) {
                continue;
            }
            String cargoDefinitionId = parts[0].trim();
            if (ResourceLocation.tryParse(cargoDefinitionId) == null) {
                continue;
            }
            try {
                out.put(cargoDefinitionId, Math.max(1, Integer.parseInt(parts[1].trim())));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    public static String serializeCargoDefinitionWeights(Map<String, Integer> weights) {
        if (weights == null || weights.isEmpty()) {
            return "";
        }

        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : weights.entrySet()) {
            String cargoDefinitionId = entry.getKey() == null ? "" : entry.getKey();
            if (ResourceLocation.tryParse(cargoDefinitionId) == null) {
                continue;
            }
            int weight = entry.getValue() == null ? 1 : Math.max(1, entry.getValue());
            parts.add(cargoDefinitionId + "=" + weight);
        }
        return String.join(", ", parts);
    }

    public static List<String> pickDisplayedCargoDefinitionIds(List<String> source, Map<String, Integer> weights, int displayCount, Random random) {
        if (source.isEmpty()) {
            return List.of();
        }
        if (displayCount <= 0 || source.size() <= displayCount) {
            return List.copyOf(source);
        }

        List<String> pool = new ArrayList<>(source);
        List<String> picked = new ArrayList<>(displayCount);
        while (!pool.isEmpty() && picked.size() < displayCount) {
            int totalWeight = 0;
            for (String cargoDefinitionId : pool) {
                totalWeight += Math.max(1, weights.getOrDefault(cargoDefinitionId, 1));
            }
            int roll = random.nextInt(Math.max(1, totalWeight));
            int cursor = 0;
            int chosenIndex = pool.size() - 1;
            for (int i = 0; i < pool.size(); i++) {
                cursor += Math.max(1, weights.getOrDefault(pool.get(i), 1));
                if (roll < cursor) {
                    chosenIndex = i;
                    break;
                }
            }
            picked.add(pool.remove(chosenIndex));
        }
        return picked;
    }

    public static Map<Long, Integer> parseWeights(String raw) {
        Map<Long, Integer> out = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) {
            return out;
        }
        for (String token : raw.split("[,\\n\\r]+")) {
            String trimmed = token.trim();
            if (trimmed.isBlank()) {
                continue;
            }
            String[] parts = trimmed.split("[:=]", 2);
            if (parts.length != 2) {
                continue;
            }
            long taskId = parseTaskId(parts[0].trim());
            if (taskId <= 0L) {
                continue;
            }
            try {
                int weight = Math.max(1, Integer.parseInt(parts[1].trim()));
                out.put(taskId, weight);
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    public static String serializeWeights(Map<Long, Integer> weights) {
        if (weights == null || weights.isEmpty()) {
            return "";
        }

        List<String> parts = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : weights.entrySet()) {
            long taskId = entry.getKey() == null ? -1L : entry.getKey();
            int weight = entry.getValue() == null ? 1 : Math.max(1, entry.getValue());
            if (taskId > 0L) {
                parts.add(taskId + "=" + weight);
            }
        }
        return String.join(", ", parts);
    }

    public static List<Long> pickDisplayedTaskIds(List<Long> source, Map<Long, Integer> weights, int displayCount, Random random) {
        if (source.isEmpty()) {
            return List.of();
        }
        if (displayCount <= 0 || source.size() <= displayCount) {
            return List.copyOf(source);
        }

        List<Long> pool = new ArrayList<>(source);
        List<Long> picked = new ArrayList<>(displayCount);
        while (!pool.isEmpty() && picked.size() < displayCount) {
            int totalWeight = 0;
            for (Long taskId : pool) {
                totalWeight += Math.max(1, weights.getOrDefault(taskId, 1));
            }
            int roll = random.nextInt(Math.max(1, totalWeight));
            int cursor = 0;
            int chosenIndex = pool.size() - 1;
            for (int i = 0; i < pool.size(); i++) {
                cursor += Math.max(1, weights.getOrDefault(pool.get(i), 1));
                if (roll < cursor) {
                    chosenIndex = i;
                    break;
                }
            }
            picked.add(pool.remove(chosenIndex));
        }
        return picked;
    }

    public static Task resolveServerTask(long taskId) {
        return ServerQuestFile.INSTANCE.getTask(taskId);
    }

    public static Task resolveClientTask(long taskId) {
        return ClientQuestFile.INSTANCE.getTask(taskId);
    }

    public static Collection<Task> getAllClientTasks() {
        Object questFile = ClientQuestFile.INSTANCE;
        if (questFile == null) {
            return List.of();
        }
        return FtbTaskLookup.unwrapTasksReflectively(questFile);
    }

    public static String subtitleForTask(Task task) {
        if (task == null) {
            return "";
        }

        if (task instanceof ShipCargoSpawnTask spawnTask) {
            return spawnTaskPriceText(spawnTask);
        }

        String altTitle = task.getAltTitle().getString();
        String title = task.getTitle().getString();
        if (!altTitle.isBlank() && !altTitle.equals(title)) {
            return altTitle;
        }
        return "";
    }

    public static Map<Long, String> buildSalePreviewSubtitles(ServerLevel level, CargoSpawnerBlockEntity spawner, String rawTaskIds) {
        Map<Long, String> out = new LinkedHashMap<>();
        if (level == null || spawner == null) {
            return out;
        }

        for (Long taskId : parseTaskIds(rawTaskIds)) {
            Task task = resolveServerTask(taskId);
            if (task instanceof ShipCargoSpawnTask spawnTask) {
                out.put(taskId, buildSalePreviewSubtitle(level, spawner, spawnTask));
            }
        }
        return out;
    }

    public static Map<String, String> buildCargoDefinitionPreviewSubtitles(ServerLevel level, CargoSpawnerBlockEntity spawner, String rawCargoDefinitionIds) {
        Map<String, String> out = new LinkedHashMap<>();
        if (level == null || spawner == null) {
            return out;
        }

        for (String cargoDefinitionId : parseCargoDefinitionIds(rawCargoDefinitionIds)) {
            CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(cargoDefinitionId);
            if (definition != null) {
                out.put(cargoDefinitionId, buildCargoDefinitionPreviewSubtitle(level, spawner, cargoDefinitionId, definition));
            }
        }
        return out;
    }

    public static Map<Long, CargoStructurePreviewSnapshot> buildStructurePreviews(ServerLevel level, List<Long> taskIds) {
        Map<Long, CargoStructurePreviewSnapshot> out = new LinkedHashMap<>();
        if (level == null || taskIds == null || taskIds.isEmpty()) {
            return out;
        }

        for (Long taskId : taskIds) {
            if (taskId == null || taskId <= 0L) {
                continue;
            }
            Task task = resolveServerTask(taskId);
            if (task instanceof ShipCargoSpawnTask spawnTask) {
                out.put(taskId, CargoStructurePreviewSnapshot.read(level, CargoDefinitionReloadListener.INSTANCE.get(spawnTask.getCargoDefinitionId())));
            }
        }
        return out;
    }

    public static Map<String, CargoStructurePreviewSnapshot> buildCargoDefinitionStructurePreviews(ServerLevel level, List<String> cargoDefinitionIds) {
        Map<String, CargoStructurePreviewSnapshot> out = new LinkedHashMap<>();
        if (level == null || cargoDefinitionIds == null || cargoDefinitionIds.isEmpty()) {
            return out;
        }

        for (String cargoDefinitionId : cargoDefinitionIds) {
            CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(cargoDefinitionId);
            if (definition != null) {
                out.put(cargoDefinitionId, CargoStructurePreviewSnapshot.read(level, definition));
            }
        }
        return out;
    }

    public static Map<Long, CargoStructurePreviewSnapshot> buildStructurePreviews(ServerLevel level, String rawTaskIds) {
        return buildStructurePreviews(level, parseTaskIds(rawTaskIds));
    }

    public static Map<Long, String> buildSalePreviewSubtitles(ServerLevel level, BlockPos center, String rawTaskIds) {
        Map<Long, String> out = new LinkedHashMap<>();
        if (level == null || center == null) {
            return out;
        }
        for (Long taskId : parseTaskIds(rawTaskIds)) {
            Task task = resolveServerTask(taskId);
            if (task != null) {
                out.put(taskId, subtitleForTask(task));
            }
        }
        return out;
    }

    public static List<Long> findPurchasableCargoTaskIds(ServerLevel level, BlockPos spawnerPos, CargoSpawnerBlockEntity spawner) {
        if (level == null || spawnerPos == null || spawner == null) {
            return List.of();
        }

        List<String> configuredTokens = tokenizeTaskIds(spawner.getTaskIdsRaw());
        if (configuredTokens.isEmpty()) {
            return List.of();
        }

        List<Long> out = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        for (String token : configuredTokens) {
            long taskId = parseTaskId(token);
            if (taskId > 0L) {
                Task task = resolveServerTask(taskId);
                if (task instanceof ShipCargoSpawnTask spawnTask
                    && !spawnTask.getCargoDefinitionId().isBlank()
                    && CargoDefinitionReloadListener.INSTANCE.has(spawnTask.getCargoDefinitionId())
                    && seen.add(task.getId())) {
                    out.add(task.getId());
                }
                continue;
            }

            for (Task task : FtbTaskLookup.getAllTasks()) {
                if (task instanceof ShipCargoSpawnTask spawnTask
                    && token.equals(spawnTask.getCargoDefinitionId())
                    && CargoDefinitionReloadListener.INSTANCE.has(spawnTask.getCargoDefinitionId())
                    && seen.add(task.getId())) {
                    out.add(task.getId());
                }
            }
        }
        return out;
    }

    public static List<String> findPurchasableCargoDefinitionIds(ServerLevel level, BlockPos spawnerPos, CargoSpawnerBlockEntity spawner) {
        if (level == null || spawnerPos == null || spawner == null) {
            return List.of();
        }
        return parseCargoDefinitionIds(spawner.getTaskIdsRaw());
    }

    public static List<Long> pickDailyDisplayedCargoTaskIds(CargoSpawnerBlockEntity spawner, List<Long> source, long dayIndex) {
        if (spawner == null || source.isEmpty()) {
            return List.of();
        }
        Map<Long, Integer> weights = parseWeights(spawner.getWeightsRaw());
        int displayCount = Math.max(1, spawner.getDisplayCount());
        long seed = spawner.getBlockPos().asLong() ^ (dayIndex * 1103515245L) ^ 0x9E3779B97F4A7C15L;
        return pickDisplayedTaskIds(source, weights, displayCount, new Random(seed));
    }

    public static List<String> pickDailyDisplayedCargoDefinitionIds(CargoSpawnerBlockEntity spawner, List<String> source, long dayIndex) {
        if (spawner == null || source.isEmpty()) {
            return List.of();
        }
        Map<String, Integer> weights = parseCargoDefinitionWeights(spawner.getWeightsRaw());
        int displayCount = Math.max(1, spawner.getDisplayCount());
        long seed = spawner.getBlockPos().asLong() ^ (dayIndex * 1103515245L) ^ 0x9E3779B97F4A7C15L;
        return pickDisplayedCargoDefinitionIds(source, weights, displayCount, new Random(seed));
    }

    public static long parseTaskId(String token) {
        if (token == null || token.isBlank()) {
            return -1L;
        }
        String trimmed = token.trim();
        try {
            long parsed = QuestObjectBase.parseCodeString(trimmed);
            if (parsed > 0L) {
                return parsed;
            }
        } catch (Exception ignored) {
        }
        try {
            if (trimmed.startsWith("0x") || trimmed.startsWith("0X")) {
                return Long.parseUnsignedLong(trimmed.substring(2), 16);
            }
            return Long.parseLong(trimmed);
        } catch (NumberFormatException ignored) {
        }
        return -1L;
    }

    private static String spawnTaskPriceText(ShipCargoSpawnTask task) {
        String paymentItemId = task.getPaymentItemId();
        int paymentItemCount = task.getPaymentItemCount();
        if (paymentItemId == null || paymentItemId.isBlank() || paymentItemCount <= 0) {
            return "基础售价: 免费";
        }

        ResourceLocation id = ResourceLocation.tryParse(paymentItemId);
        if (id == null) {
            return "基础售价: " + paymentItemId + " x" + paymentItemCount;
        }

        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == Items.AIR) {
            return "基础售价: " + paymentItemId + " x" + paymentItemCount;
        }
        return "基础售价: " + item.getDescription().getString() + " x" + paymentItemCount;
    }

    private static String buildSalePreviewSubtitle(ServerLevel level, CargoSpawnerBlockEntity spawner, ShipCargoSpawnTask task) {
        String marketId = effectiveMarketId(spawner);
        double priceMultiplier = CargoTypePriceMultipliers.multiplierFor(spawner.getSellTypeMultipliersRaw(), task.getCargoType());
        double currentMarketMultiplier = MarketEconomyHelper.currentBuyModifier(level, marketId, task.getCargoDefinitionId());
        double yesterdayMarketMultiplier = MarketEconomyHelper.yesterdayBuyModifier(level, marketId, task.getCargoDefinitionId());

        int currentPrice = Math.max(0, (int) Math.round(task.getBasePrice() * priceMultiplier * currentMarketMultiplier));
        int yesterdayPrice = Math.max(0, (int) Math.round(task.getBasePrice() * priceMultiplier * yesterdayMarketMultiplier));
        int deltaPercent = yesterdayPrice <= 0 ? 0 : MarketEconomyHelper.deltaPercent(currentPrice, yesterdayPrice);

        String priceText = currentPriceText(task.getPaymentItemId(), currentPrice);
        String deltaText = formatDelta(deltaPercent);
        return "当前售价: " + priceText + "  较昨日:" + deltaText;
    }

    private static String currentPriceText(String paymentItemId, int price) {
        if (safeString(paymentItemId).isBlank() || price <= 0) {
            return "免费";
        }

        ResourceLocation id = ResourceLocation.tryParse(paymentItemId);
        if (id == null) {
            return paymentItemId + " x" + price;
        }

        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == Items.AIR) {
            return paymentItemId + " x" + price;
        }
        return item.getDescription().getString() + " x" + price;
    }

    private static String buildCargoDefinitionPreviewSubtitle(ServerLevel level, CargoSpawnerBlockEntity spawner, String cargoDefinitionId, CargoDefinition definition) {
        String marketId = effectiveMarketId(spawner);
        double priceMultiplier = CargoTypePriceMultipliers.multiplierFor(spawner.getSellTypeMultipliersRaw(), definition.cargoType());
        double currentMarketMultiplier = MarketEconomyHelper.currentBuyModifier(level, marketId, cargoDefinitionId);
        double yesterdayMarketMultiplier = MarketEconomyHelper.yesterdayBuyModifier(level, marketId, cargoDefinitionId);

        int currentPrice = Math.max(0, (int) Math.round(definition.baseBuyPrice() * priceMultiplier * currentMarketMultiplier));
        int yesterdayPrice = Math.max(0, (int) Math.round(definition.baseBuyPrice() * priceMultiplier * yesterdayMarketMultiplier));
        int deltaPercent = yesterdayPrice <= 0 ? 0 : MarketEconomyHelper.deltaPercent(currentPrice, yesterdayPrice);

        String priceText = currentPriceText(definition.currencyId(), currentPrice);
        String deltaText = formatDelta(deltaPercent);
        return "等级: " + definition.cargoLevel() + "  当前售价: " + priceText + "  较昨日:" + deltaText;
    }

    private static String effectiveMarketId(CargoSpawnerBlockEntity spawner) {
        if (spawner == null) {
            return "";
        }
        String marketId = safeString(spawner.getMarketId());
        return marketId.isBlank() ? spawner.pointKey() : marketId;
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

    private static String safeString(String value) {
        return value == null ? "" : value.trim();
    }
}
