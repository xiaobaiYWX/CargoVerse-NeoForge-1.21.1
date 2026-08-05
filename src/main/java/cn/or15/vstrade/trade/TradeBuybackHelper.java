package cn.or15.vstrade.trade;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.blockentity.ShipIdentifierBlockEntity;
import cn.or15.vstrade.cargo.CargoAffixHelper;
import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.cargo.CargoDefinitionReloadListener;
import cn.or15.vstrade.cargo.CargoDisplayInfo;
import cn.or15.vstrade.cargo.CargoInstanceSnapshot;
import cn.or15.vstrade.cargo.CargoInstanceRepository;
import cn.or15.vstrade.cargo.CargoRuntimeSavedData;
import cn.or15.vstrade.compat.FtbQuestCompat;
import cn.or15.vstrade.currency.CurrencyService;
import cn.or15.vstrade.menu.CargoStructurePreviewSnapshot;
import cn.or15.vstrade.menu.CargoPricePreview;
import cn.or15.vstrade.menu.ShipIdentifierMenu;
import cn.or15.vstrade.cargo.CargoRemovalHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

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

        UUID ownerId = player.getUUID();
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        List<ShipIdentifierMenu.BuybackPreviewEntry> out = new ArrayList<>();
        for (CandidateMatch match : findMatchingCandidates(sensor, ownerId, repository)) {
            CargoRuntimeSavedData.Entry runtimeEntry = match.runtimeEntry();
            String cargoType = match.cargoType();
            out.add(new ShipIdentifierMenu.BuybackPreviewEntry(
                runtimeEntry.shipId(),
                runtimeEntry.cargoDefinitionId(),
                cargoType,
                runtimeEntry.snapshot().cargoLevel(),
                previewTitle(runtimeEntry),
                runtimeEntry.snapshot().mass(),
                runtimeEntry.snapshot(),
                buildPricePreview(level, sensor, runtimeEntry, cargoType)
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
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);

        sensor.scanNearbyShips(level);
        sensor.markUpdated();

        CandidateMatch match = findSelectedCandidate(sensor, ownerId, repository, selectedShipId);
        if (match == null) {
            return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.no_valid_cargo"));
        }

        if (match.runtimeEntry().isInvalid()) {
            return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.invalid_cargo", safe(match.runtimeEntry().invalidReason())));
        }

        int payout = computePayout(level, sensor, match.runtimeEntry(), match.cargoType());
        String payoutItemId = match.runtimeEntry().snapshot().currencyId();
        if (payout > 0 && payoutItemId.isBlank()) {
            return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.missing_currency"));
        }

        if (payout > 0) {
            if (!CurrencyService.isValid(payoutItemId)) {
                return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.invalid_currency", payoutItemId));
            }
            CurrencyService.give(player, payoutItemId, payout);
        }

        double soldMass = match.runtimeEntry().snapshot().mass();
        double saleIntegrityRatio = integrityRatio(match.runtimeEntry());
        int baseTradePointExperience = match.runtimeEntry().snapshot().tradePointExperience();
        int tradePointExperience = CargoIntegrityReward.apply(baseTradePointExperience, saleIntegrityRatio);
        CargoRemovalHelper.remove(level, match.runtimeEntry().shipId());
        clearSpawnerIfMatched(level, match.runtimeEntry());
        repository.clearOwned(ownerId, match.runtimeEntry().shipId());
        TradePointEconomyHelper.recordSale(
            level,
            effectiveTradePointId(sensor),
            match.runtimeEntry().cargoDefinitionId(),
            match.cargoType(),
            payout,
            tradePointExperience,
            match.runtimeEntry().snapshot().cargoUnits()
        );
        int licenseExperience = CargoIntegrityReward.apply(
            match.runtimeEntry().snapshot().licenseExperience(),
            saleIntegrityRatio
        );
        CargoShippingLicenseSavedData.get(level).addExperience(ownerId, licenseExperience);
        PlayerShippingStatsSavedData.get(level).recordSale(
            ownerId,
            payout,
            saleIntegrityRatio,
            soldMass,
            level.getGameTime(),
            match.runtimeEntry().spawnGameTime(),
            ShippingStatsConfigReloadListener.INSTANCE.get().integrityScoreStep()
        );
        FtbQuestCompat.recordSale(player, match.runtimeEntry().cargoDefinitionId());

        String cargoName = CargoDisplayInfo.fromSnapshot(
            match.runtimeEntry().shipId(),
            match.runtimeEntry().cargoDefinitionId(),
            match.runtimeEntry().snapshot(),
            match.runtimeEntry().status(),
            match.runtimeEntry().integrity(),
            match.runtimeEntry().maxIntegrity(),
            match.runtimeEntry().maxIntegrity() <= 0.0D ? -1.0D : match.runtimeEntry().integrity() / match.runtimeEntry().maxIntegrity(),
            match.runtimeEntry().spawnGameTime()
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
                                                         CargoInstanceRepository repository,
                                                        long selectedShipId) {
        List<CandidateMatch> matches = findMatchingCandidates(sensor, ownerId, repository);
        for (CandidateMatch match : matches) {
            if (match.runtimeEntry().shipId() == selectedShipId) {
                return match;
            }
        }
        return null;
    }

    private static List<CandidateMatch> findMatchingCandidates(ShipIdentifierBlockEntity sensor,
                                                               UUID ownerId,
                                                               CargoInstanceRepository repository) {
        List<CandidateMatch> matches = new ArrayList<>();
        for (CompoundTag candidate : orderedCandidates(sensor)) {
            long shipId = candidate.getLong("ShipId");
            if (shipId <= 0L) {
                continue;
            }

            CargoInstanceRepository.CargoInstance instance = repository.findOwnedByShipId(ownerId, shipId);
            CargoRuntimeSavedData.Entry runtimeEntry = instance == null ? null : instance.runtime();
            if (runtimeEntry == null) {
                continue;
            }

            CargoInstanceSnapshot snapshot = runtimeEntry.snapshot();
            String cargoType = CargoType.normalize(snapshot.cargoType());
            if (snapshot.isEmpty() || !sensor.acceptsCargoType(cargoType)) {
                continue;
            }

            if (runtimeEntry.isInvalid()) {
                continue;
            }

            matches.add(new CandidateMatch(candidate.copy(), runtimeEntry, cargoType));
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

    private static int computePayout(ServerLevel level,
                                     ShipIdentifierBlockEntity sensor,
                                     CargoRuntimeSavedData.Entry runtimeEntry,
                                     String cargoType) {
        String cargoDefinitionId = runtimeEntry.cargoDefinitionId();
        double tradePointMultiplier = level == null
            ? 1.0D
            : TradePointEconomyHelper.currentSellModifier(level, effectiveTradePointId(sensor), cargoDefinitionId, cargoType);
        return applyIntegrity(
            Math.max(0, (int) Math.round(runtimeEntry.snapshot().baseSellPrice() * tradePointMultiplier)),
            runtimeEntry
        );
    }

    private static CargoPricePreview buildPricePreview(ServerLevel level,
                                                       ShipIdentifierBlockEntity sensor,
                                                       CargoRuntimeSavedData.Entry runtimeEntry,
                                                       String cargoType) {
        String tradePointId = effectiveTradePointId(sensor);
        String cargoDefinitionId = runtimeEntry.cargoDefinitionId();
        double currentTradePointMultiplier = TradePointEconomyHelper.currentSellModifier(level, tradePointId, cargoDefinitionId, cargoType);
        int marketPrice = runtimeEntry.snapshot().baseSellPrice();
        int currentPrice = applyIntegrity(
            Math.max(0, (int) Math.round(marketPrice * currentTradePointMultiplier)),
            runtimeEntry
        );
        int deltaPercent = marketPrice <= 0 ? 0 : TradePointEconomyHelper.deltaPercent(currentPrice, marketPrice);
        String invalidReason = runtimeEntry == null || !runtimeEntry.isInvalid() ? "" : safe(runtimeEntry.invalidReason());
        return new CargoPricePreview(
            CurrencyService.displayName(runtimeEntry.snapshot().currencyId()),
            currentPrice,
            marketPrice,
            deltaPercent,
            integrityRatio(runtimeEntry),
            runtimeEntry != null && !runtimeEntry.isInvalid(),
            invalidReason
        );
    }

    private static int applyIntegrity(int price, CargoRuntimeSavedData.Entry runtimeEntry) {
        return CargoIntegrityReward.apply(price, integrityRatio(runtimeEntry));
    }

    private static double integrityRatio(CargoRuntimeSavedData.Entry runtimeEntry) {
        if (runtimeEntry == null || CargoAffixHelper.parseAffixIds(runtimeEntry.snapshot().affixIdsRaw()).isEmpty()) {
            return -1.0D;
        }
        return runtimeEntry.integrityRatio();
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
        return CurrencyService.displayName(itemId);
    }

    private static String previewTitle(CargoRuntimeSavedData.Entry runtimeEntry) {
        if (runtimeEntry != null && !runtimeEntry.snapshot().isEmpty()
            && !runtimeEntry.snapshot().displayName().isBlank()) {
            return runtimeEntry.snapshot().displayName();
        }
        String cargoName = safe(runtimeEntry == null ? "" : runtimeEntry.spawnedCargoName());
        if (!cargoName.isBlank()) {
            return cargoName;
        }
        return safe(runtimeEntry == null ? "" : runtimeEntry.cargoDefinitionId());
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private record CandidateMatch(
        CompoundTag candidate,
        CargoRuntimeSavedData.Entry runtimeEntry,
        String cargoType
    ) {
    }

}

