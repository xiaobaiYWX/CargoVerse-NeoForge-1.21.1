package cn.or15.vstrade.trade;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.blockentity.ShipIdentifierBlockEntity;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoRuntimeSavedData;
import cn.or15.vstrade.cargo.CargoDefinitionSelection;
import cn.or15.vstrade.compat.FtbQuestCompat;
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

        ConfiguredCargoFilters configured = ConfiguredCargoFilters.parse(sensor.getCargoDefinitionIdsRaw());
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
            out.add(new ShipIdentifierMenu.BuybackPreviewEntry(
                runtimeEntry == null ? -1L : runtimeEntry.shipId(),
                definition.id().toString(),
                runtimeEntry == null ? definition.cargoLevel() : runtimeEntry.cargoLevel(),
                previewTitle(definition, runtimeEntry),
                buildPreviewSubtitle(level, sensor, definition, runtimeEntry)
            ));
        }
        return out;
    }

    public static BuybackResult tryBuyback(ServerPlayer player, ShipIdentifierBlockEntity sensor, long selectedShipId) {
        if (player == null || sensor == null || selectedShipId <= 0L || !(player.level() instanceof ServerLevel level)) {
            return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.no_valid_cargo"));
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

        int payout = computePayout(level, sensor, match.definition(), match.runtimeEntry());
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
        MarketEconomyHelper.recordSale(level, effectiveMarketId(sensor), match.runtimeEntry().cargoDefinitionId());
        int licenseExperience = CargoIntegrityReward.apply(
            match.definition().licenseExperience(),
            match.runtimeEntry().integrityRatio()
        );
        CargoShippingLicenseSavedData.get(level).addExperience(ownerId, licenseExperience);
        FtbQuestCompat.recordSale(player, match.runtimeEntry().cargoDefinitionId());

        String cargoName = safe(match.runtimeEntry().spawnedCargoName()).isBlank()
            ? safe(match.runtimeEntry().cargoDefinitionId())
            : safe(match.runtimeEntry().spawnedCargoName());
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
            if (definition == null || !configured.matches(definition, runtimeEntry)) {
                continue;
            }

            if (!matchesTemplate(runtimeEntry, definition)) {
                continue;
            }

            matches.add(new CandidateMatch(candidate.copy(), runtimeEntry, definition));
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
                                     CargoRuntimeSavedData.Entry runtimeEntry) {
        double multiplier = CargoTypePriceMultipliers.multiplierFor(sensor.getBuyTypeMultipliersRaw(), definition.cargoType());
        String cargoDefinitionId = runtimeEntry == null ? definition.id().toString() : runtimeEntry.cargoDefinitionId();
        double marketMultiplier = level == null
            ? 1.0D
            : MarketEconomyHelper.currentSellModifier(level, effectiveMarketId(sensor), cargoDefinitionId);
        return applyIntegrity(
            Math.max(0, (int) Math.round(definition.baseSellPrice() * multiplier * marketMultiplier)),
            runtimeEntry
        );
    }

    private static String buildPreviewSubtitle(ServerLevel level,
                                               ShipIdentifierBlockEntity sensor,
                                               CargoDefinition definition,
                                               CargoRuntimeSavedData.Entry runtimeEntry) {
        double multiplier = CargoTypePriceMultipliers.multiplierFor(sensor.getBuyTypeMultipliersRaw(), definition.cargoType());
        String marketId = effectiveMarketId(sensor);
        String cargoDefinitionId = runtimeEntry == null ? definition.id().toString() : runtimeEntry.cargoDefinitionId();
        double currentMarketMultiplier = MarketEconomyHelper.currentSellModifier(level, marketId, cargoDefinitionId);
        double yesterdayMarketMultiplier = MarketEconomyHelper.yesterdaySellModifier(level, marketId, cargoDefinitionId);
        int currentPrice = applyIntegrity(
            Math.max(0, (int) Math.round(definition.baseSellPrice() * multiplier * currentMarketMultiplier)),
            runtimeEntry
        );
        int yesterdayPrice = applyIntegrity(
            Math.max(0, (int) Math.round(definition.baseSellPrice() * multiplier * yesterdayMarketMultiplier)),
            runtimeEntry
        );
        int deltaPercent = yesterdayPrice <= 0 ? 0 : MarketEconomyHelper.deltaPercent(currentPrice, yesterdayPrice);
        String subtitle = Component.translatable(
            "message.cargoverse.buyback.preview.subtitle",
            payoutText(resolvedPayoutItemId(definition), currentPrice),
            formatDelta(deltaPercent),
            Math.round(integrityRatio(runtimeEntry) * 100.0D)
        ).getString();
        if (runtimeEntry != null && runtimeEntry.isInvalid()) {
            String invalidReason = safe(runtimeEntry.invalidReason());
            subtitle += invalidReason.isBlank()
                ? Component.translatable("message.cargoverse.buyback.preview.invalid").getString()
                : Component.translatable("message.cargoverse.buyback.preview.invalid_reason", invalidReason).getString();
        }
        return subtitle;
    }

    private static String resolvedPayoutItemId(CargoDefinition definition) {
        return safe(definition.currencyId());
    }

    private static int applyIntegrity(int price, CargoRuntimeSavedData.Entry runtimeEntry) {
        return CargoIntegrityReward.apply(price, integrityRatio(runtimeEntry));
    }

    private static double integrityRatio(CargoRuntimeSavedData.Entry runtimeEntry) {
        return runtimeEntry == null ? 1.0D : runtimeEntry.integrityRatio();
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
            return Component.translatable("message.cargoverse.buyback.preview.no_payout").getString();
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
        CargoDefinition definition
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

