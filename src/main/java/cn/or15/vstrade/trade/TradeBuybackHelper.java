package cn.or15.vstrade.trade;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.blockentity.ShipIdentifierBlockEntity;
import cn.or15.vstrade.cargo.CargoAffixHelper;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoDisplayInfo;
import cn.or15.vstrade.cargo.CargoRuntimeSavedData;
import cn.or15.vstrade.cargo.CargoDefinitionSelection;
import cn.or15.vstrade.compat.FtbQuestCompat;
import cn.or15.vstrade.menu.CargoStructurePreviewSnapshot;
import cn.or15.vstrade.menu.CargoPricePreview;
import cn.or15.vstrade.menu.ShipIdentifierMenu;
import cn.or15.vstrade.cargo.CargoRemovalHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class TradeBuybackHelper {
    private TradeBuybackHelper() {
    }

    public static List<ShipIdentifierMenu.BuybackPreviewEntry> buildPreviewEntries(ServerPlayer player, ShipIdentifierBlockEntity sensor) {
        if (player == null || sensor == null || !(player.level() instanceof ServerLevel level)) {
            return List.of();
        }
        if (!sensor.isTradePointBound()) {
            return List.of();
        }

        ConfiguredCargoFilters configured = ConfiguredCargoFilters.parse(sensor.getCargoDefinitionIdsRaw());
        Map<String, String> selectedBuybackTypes = sensor.selectedBuybackCargoTypes();
        UUID ownerId = player.getUUID();
        CargoRuntimeSavedData runtimeData = CargoRuntimeSavedData.get(level);
        Map<String, CandidateMatch> availableByDefinition = new LinkedHashMap<>();
        for (CandidateMatch match : findMatchingCandidates(sensor, ownerId, runtimeData, configured)) {
            availableByDefinition.putIfAbsent(match.definition().id().toString(), match);
        }

        List<ShipIdentifierMenu.BuybackPreviewEntry> out = new ArrayList<>();
        for (String definitionId : configured.definitionIds()) {
            CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(definitionId);
            if (definition == null || definition.baseSellPrice() < 0) {
                continue;
            }
            CandidateMatch match = availableByDefinition.get(definition.id().toString());
            CargoRuntimeSavedData.Entry runtimeEntry = match == null ? null : match.runtimeEntry();
            String cargoType = match == null ? selectedBuybackTypes.getOrDefault(definition.id().toString(), "") : match.cargoType();
            out.add(new ShipIdentifierMenu.BuybackPreviewEntry(
                runtimeEntry == null ? -1L : runtimeEntry.shipId(),
                definition.id().toString(),
                cargoType,
                runtimeEntry == null ? definition.cargoLevel() : runtimeEntry.cargoLevel(),
                previewTitle(definition, runtimeEntry),
                buildPricePreview(level, sensor, definition, runtimeEntry, cargoType)
            ));
        }
        return out;
    }

    public static BuybackResult tryBuyback(ServerPlayer player, ShipIdentifierBlockEntity sensor, long selectedShipId) {
        if (player == null || sensor == null || selectedShipId <= 0L || !(player.level() instanceof ServerLevel level)) {
            return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.no_valid_cargo"));
        }
        if (!sensor.isTradePointBound()) {
            return BuybackResult.failure(Component.translatable("message.cargoverse.trade_point.unbound"));
        }

        UUID ownerId = player.getUUID();
        CargoRuntimeSavedData runtimeData = CargoRuntimeSavedData.get(level);

        sensor.scanNearbyShips(level);
        sensor.markUpdated();

        CandidateMatch match = findSelectedCandidate(sensor, ownerId, runtimeData, ConfiguredCargoFilters.parse(sensor.getCargoDefinitionIdsRaw()), selectedShipId);
        if (match == null) {
            return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.no_valid_cargo"));
        }

        if (match.runtimeEntry().isInvalid()) {
            return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.invalid_cargo", safe(match.runtimeEntry().invalidReason())));
        }

        int payout = computePayout(level, sensor, match.definition(), match.runtimeEntry(), match.cargoType());
        String payoutItemId = resolvedPayoutItemId(match.definition());
        if (payout > 0 && payoutItemId.isBlank()) {
            return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.missing_currency"));
        }

        if (payout > 0) {
            Item payoutItem = resolveItem(payoutItemId);
            if (payoutItem == null) {
                return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.invalid_currency", payoutItemId));
            }
            giveItems(player, payoutItem, payout);
        }

        CargoRemovalHelper.remove(level, match.runtimeEntry().shipId());
        clearSpawnerIfMatched(level, match.runtimeEntry());
        runtimeData.clearByShipId(ownerId, match.runtimeEntry().shipId());
        TradePointEconomyHelper.recordSale(level, effectiveTradePointId(sensor), match.runtimeEntry().cargoDefinitionId(), match.cargoType(), payout);
        double saleIntegrityRatio = integrityRatio(match.runtimeEntry());
        int licenseExperience = CargoIntegrityReward.apply(
            match.definition().variant(match.cargoType()).licenseExperience(),
            saleIntegrityRatio
        );
        CargoShippingLicenseSavedData.get(level).addExperience(ownerId, licenseExperience);
        CargoStructurePreviewSnapshot preview = CargoStructurePreviewSnapshot.read(level, match.definition(), match.cargoType());
        PlayerShippingStatsSavedData.get(level).recordSale(
            ownerId,
            payout,
            saleIntegrityRatio,
            preview.mass(),
            level.getGameTime(),
            match.runtimeEntry().spawnGameTime(),
            ShippingStatsConfigReloadListener.INSTANCE.get().integrityScoreStep()
        );
        FtbQuestCompat.recordSale(player, match.runtimeEntry().cargoDefinitionId());

        String cargoName = CargoDisplayInfo.fromInstance(
            match.runtimeEntry().shipId(),
            null,
            match.runtimeEntry(),
            match.definition(),
            CargoStructurePreviewSnapshot.EMPTY
        ).title();
        if (payout > 0) {
            return BuybackResult.success(Component.translatable("message.cargoverse.buyback.sold_with_payout", cargoName, payoutItemName(payoutItemId), payout));
        } else {
            return BuybackResult.success(Component.translatable("message.cargoverse.buyback.sold", cargoName));
        }
    }

    public record BuybackResult(boolean success, Component message) {
        public static BuybackResult success(Component message) {
            return new BuybackResult(true, message == null ? Component.empty() : message);
        }

        public static BuybackResult failure(Component message) {
            return new BuybackResult(false, message == null ? Component.empty() : message);
        }
    }

    private static CandidateMatch findSelectedCandidate(ShipIdentifierBlockEntity sensor,
                                                        UUID ownerId,
                                                        CargoRuntimeSavedData runtimeData,
                                                        ConfiguredCargoFilters configured,
                                                        long selectedShipId) {
        List<CandidateMatch> matches = findMatchingCandidates(sensor, ownerId, runtimeData, configured);
        for (CandidateMatch match : matches) {
            if (match.runtimeEntry().shipId() == selectedShipId) {
                return match;
            }
        }
        return null;
    }

    private static List<CandidateMatch> findMatchingCandidates(ShipIdentifierBlockEntity sensor,
                                                               UUID ownerId,
                                                               CargoRuntimeSavedData runtimeData,
                                                               ConfiguredCargoFilters configured) {
        if (configured == null || configured.isEmpty()) {
            return List.of();
        }

        Map<String, String> selectedBuybackTypes = sensor.selectedBuybackCargoTypes();
        List<CandidateMatch> matches = new ArrayList<>();
        for (CompoundTag candidate : orderedCandidates(sensor)) {
            long shipId = candidate.getLong("ShipId");
            if (shipId <= 0L) {
                continue;
            }

            CargoRuntimeSavedData.Entry runtimeEntry = runtimeData.findByShipId(ownerId, shipId);
            if (runtimeEntry == null) {
                continue;
            }

            CargoDefinition definition = resolveDefinition(runtimeEntry);
            String cargoType = CargoType.normalize(candidate.getString("CargoType"));
            String selectedType = definition == null ? "" : selectedBuybackTypes.getOrDefault(definition.id().toString(), "");
            if (definition == null
                || !configured.matches(definition, runtimeEntry)
                || !sensor.acceptsCargoType(cargoType)
                || !cargoType.equals(selectedType)) {
                continue;
            }

            if (!matchesTemplate(runtimeEntry, definition)) {
                continue;
            }

            matches.add(new CandidateMatch(candidate.copy(), runtimeEntry, definition, cargoType));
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

    private static CargoDefinition resolveDefinition(CargoRuntimeSavedData.Entry runtimeEntry) {
        String cargoDefinitionId = safe(runtimeEntry == null ? "" : runtimeEntry.cargoDefinitionId());
        if (cargoDefinitionId.isBlank()) {
            return null;
        }
        return CargoDefinitionReloadListener.INSTANCE.get(cargoDefinitionId);
    }

    private static boolean matchesTemplate(CargoRuntimeSavedData.Entry runtimeEntry,
                                           CargoDefinition definition) {
        if (runtimeEntry.isInvalid()) {
            return false;
        }

        return definition.baseSellPrice() >= 0;
    }

    private static int computePayout(ServerLevel level,
                                     ShipIdentifierBlockEntity sensor,
                                     CargoDefinition definition,
                                     CargoRuntimeSavedData.Entry runtimeEntry,
                                     String cargoType) {
        String cargoDefinitionId = runtimeEntry == null ? definition.id().toString() : runtimeEntry.cargoDefinitionId();
        double tradePointMultiplier = level == null
            ? 1.0D
            : TradePointEconomyHelper.currentSellModifier(level, effectiveTradePointId(sensor), cargoDefinitionId, cargoType);
        return applyIntegrity(
            Math.max(0, (int) Math.round(definition.baseSellPrice() * tradePointMultiplier)),
            runtimeEntry
        );
    }

    private static CargoPricePreview buildPricePreview(ServerLevel level,
                                                       ShipIdentifierBlockEntity sensor,
                                                       CargoDefinition definition,
                                                       CargoRuntimeSavedData.Entry runtimeEntry,
                                                       String cargoType) {
        String tradePointId = effectiveTradePointId(sensor);
        String cargoDefinitionId = runtimeEntry == null ? definition.id().toString() : runtimeEntry.cargoDefinitionId();
        double currentTradePointMultiplier = TradePointEconomyHelper.currentSellModifier(level, tradePointId, cargoDefinitionId, cargoType);
        double yesterdayTradePointMultiplier = TradePointEconomyHelper.yesterdaySellModifier(level, tradePointId, cargoDefinitionId, cargoType);
        int currentPrice = applyIntegrity(
            Math.max(0, (int) Math.round(definition.baseSellPrice() * currentTradePointMultiplier)),
            runtimeEntry
        );
        int yesterdayPrice = applyIntegrity(
            Math.max(0, (int) Math.round(definition.baseSellPrice() * yesterdayTradePointMultiplier)),
            runtimeEntry
        );
        int deltaPercent = yesterdayPrice <= 0 ? 0 : TradePointEconomyHelper.deltaPercent(currentPrice, yesterdayPrice);
        String invalidReason = runtimeEntry == null || !runtimeEntry.isInvalid() ? "" : safe(runtimeEntry.invalidReason());
        return new CargoPricePreview(
            resolvedPayoutItemId(definition),
            currentPrice,
            yesterdayPrice,
            deltaPercent,
            integrityRatio(runtimeEntry),
            runtimeEntry != null && !runtimeEntry.isInvalid(),
            invalidReason
        );
    }

    private static String resolvedPayoutItemId(CargoDefinition definition) {
        return safe(definition.currencyId());
    }

    private static int applyIntegrity(int price, CargoRuntimeSavedData.Entry runtimeEntry) {
        return CargoIntegrityReward.apply(price, integrityRatio(runtimeEntry));
    }

    private static double integrityRatio(CargoRuntimeSavedData.Entry runtimeEntry) {
        if (runtimeEntry == null || CargoAffixHelper.parseAffixIds(runtimeEntry.affixIdsRaw()).isEmpty()) {
            return -1.0D;
        }
        return runtimeEntry.integrityRatio();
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

    private static void clearSpawnerIfMatched(ServerLevel level, CargoRuntimeSavedData.Entry runtimeEntry) {
        BlockPos pos = new BlockPos(runtimeEntry.spawnerX(), runtimeEntry.spawnerY(), runtimeEntry.spawnerZ());
        if (level.getBlockEntity(pos) instanceof CargoSpawnerBlockEntity spawner
            && spawner.getLastSpawnedShipId() == runtimeEntry.shipId()) {
            spawner.clearLastSpawnedData("sold");
        }
    }

    private static String effectiveTradePointId(ShipIdentifierBlockEntity sensor) {
        if (sensor == null) {
            return "";
        }
        String tradePointId = safe(sensor.getTradePointId());
        return tradePointId;
    }

    private static String payoutItemName(String itemId) {
        Item item = resolveItem(itemId);
        return item == null ? itemId : item.getDescription().getString();
    }

    private static String previewTitle(CargoDefinition definition, CargoRuntimeSavedData.Entry runtimeEntry) {
        String cargoName = safe(runtimeEntry == null ? "" : runtimeEntry.spawnedCargoName());
        if (!cargoName.isBlank()) {
            return cargoName;
        }
        String displayName = safe(definition == null ? "" : definition.displayName());
        if (!displayName.isBlank()) {
            return displayName;
        }
        return definition == null ? "" : definition.id().toString();
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private record CandidateMatch(
        CompoundTag candidate,
        CargoRuntimeSavedData.Entry runtimeEntry,
        CargoDefinition definition,
        String cargoType
    ) {
    }

    private record ConfiguredCargoFilters(Set<String> definitionIds) {
        static ConfiguredCargoFilters parse(String raw) {
            Set<String> definitionIds = new LinkedHashSet<>();
            for (String cargoDefinitionId : CargoDefinitionSelection.parseCargoDefinitionIds(raw)) {
                definitionIds.add(cargoDefinitionId);
            }
            return new ConfiguredCargoFilters(definitionIds);
        }

        boolean isEmpty() {
            return this.definitionIds.isEmpty();
        }

        boolean matches(CargoDefinition definition, CargoRuntimeSavedData.Entry runtimeEntry) {
            String runtimeDefinitionId = safe(runtimeEntry == null ? "" : runtimeEntry.cargoDefinitionId());
            if (!runtimeDefinitionId.isBlank() && this.definitionIds.contains(runtimeDefinitionId)) {
                return true;
            }
            return definition != null && this.definitionIds.contains(definition.id().toString());
        }
    }
}

