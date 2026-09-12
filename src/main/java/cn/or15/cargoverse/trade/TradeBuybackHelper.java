package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.ShipIdentifierBlockEntity;
import cn.or15.cargoverse.cargo.CargoAffixHelper;
import cn.or15.cargoverse.cargo.CargoDisplayInfo;
import cn.or15.cargoverse.cargo.CargoDisplaySnapshot;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.compat.FtbQuestCompat;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.menu.CargoPricePreview;
import cn.or15.cargoverse.menu.ShipIdentifierMenu;
import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.cargo.CargoRemovalHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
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
            CargoContainerInstance asset = match.asset();
            String cargoGood = match.cargoGood();
            CargoDisplaySnapshot snapshot = CargoDisplaySnapshot.fromAsset(asset);
            out.add(new ShipIdentifierMenu.BuybackPreviewEntry(
                asset.containerId(),
                asset.containerDefinitionId(),
                cargoGood,
                asset.container().sizeClass(),
                previewTitle(asset),
                asset.totalMass(),
                snapshot,
                buildPricePreview(level, sensor, asset, cargoGood)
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
        if (!PlayerShippingProfileSavedData.get(level)
            .isRegistered(player.getUUID())) {
            return BuybackResult.failure(Component.translatable(
                "message.cargoverse.buyback.license_required"));
        }

        UUID ownerId = player.getUUID();
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);

        sensor.scanNearbyShips(level);
        sensor.markUpdated();

        CandidateMatch match = findSelectedCandidate(sensor, ownerId, repository, selectedShipId);
        if (match == null) {
            return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.no_valid_cargo"));
        }

        if (match.asset().isInvalid() || match.asset().load().isInvalid()) {
            return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.invalid_cargo",
                safe(match.asset().load().invalidReason())));
        }

        CargoContainerInstance asset = match.asset();
        var state = TradePointDayProcessor.recoveredState(level, effectiveTradePointId(sensor));
        var goodId = net.minecraft.resources.ResourceLocation.tryParse(match.cargoGood());
        if (cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get().good(goodId).isEmpty()
            || state.resourceCatalog().acquisition(match.cargoGood()).isEmpty()) {
            return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.no_valid_cargo"));
        }
        var acquisition = state.resourceCatalog().acquisition(match.cargoGood()).orElseThrow();
        double remaining = !acquisition.createInventory() || acquisition.acceptWhenFull()
            ? Double.MAX_VALUE : acquisition.capacityPerGood()
                - state.inputsCargoUnits().getOrDefault(match.cargoGood(), 0D);
        if (asset.load().units() > remaining) {
            return BuybackResult.failure(Component.translatable(
                "message.cargoverse.buyback.inventory_full"));
        }
        int payout = computePayout(level, sensor, asset, match.cargoGood());
        String payoutCurrencyId = asset.load().currencyId();
        if (payout > 0 && payoutCurrencyId.isBlank()) {
            return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.missing_currency"));
        }

        if (payout > 0) {
            if (!CurrencyService.isValid(payoutCurrencyId)) {
                return BuybackResult.failure(Component.translatable("message.cargoverse.buyback.invalid_currency", payoutCurrencyId));
            }
            if (!CurrencyService.give(player, payoutCurrencyId, payout)) {
                return BuybackResult.failure(Component.translatable(
                    "message.cargoverse.buyback.payment_failed"));
            }
        }

        double saleIntegrityRatio = integrityRatio(asset);
        int baseTradePointExperience = asset.load().tradePointExperience();
        int tradePointExperience = CargoIntegrityReward.apply(baseTradePointExperience, saleIntegrityRatio);
        if (asset.starterContainer()) repository.save(asset.withLoad(CargoLoad.EMPTY));
        else CargoRemovalHelper.request(level, asset.containerId());
        TradePointTransactionService.recordSale(
            level,
            effectiveTradePointId(sensor),
            match.cargoGood(),
            payout,
            tradePointExperience,
            asset.load().units()
        );
        PlayerShippingProfileSavedData profiles =
            PlayerShippingProfileSavedData.get(level);
        ManufacturerTradeService.recordDiscovery(level,
            effectiveTradePointId(sensor), ownerId);
        ManufacturerTradeService.Contribution contribution =
            ManufacturerTradeService.supplyContribution(level,
                effectiveTradePointId(sensor), match.cargoGood(),
                asset.load().units());
        if (contribution.awarded()) {
            profiles.addManufacturerReputation(ownerId,
                    contribution.manufacturer(),
                    contribution.points());
        }
        int licenseExperience = CargoIntegrityReward.apply(
            asset.load().licenseExperience(),
            saleIntegrityRatio
        );
        CargoShippingLicenseSavedData.get(level).addExperience(ownerId, licenseExperience);
        String tradePointId = effectiveTradePointId(sensor);
        PlayerShippingStyleSavedData shippingStyle =
            PlayerShippingStyleSavedData.get(level);
        PlayerShippingStyleSavedData.CompletedLeg completedLeg =
            shippingStyle.completedLeg(ownerId, tradePointId, asset);
        shippingStyle.recordPortMutation(level,
            ownerId, tradePointId, asset,
            asset.withLoad(CargoLoad.EMPTY));
        PlayerCareerStatisticsSavedData careerStatistics =
            PlayerCareerStatisticsSavedData.get(level);
        CargoTradeCareerStatistics.recordDelivery(careerStatistics, ownerId,
            completedLeg, tradePointId, asset.load(), CargoLoad.EMPTY,
            asset.load().units(), payout, System.currentTimeMillis());
        FtbQuestCompat.recordSale(player, asset.containerDefinitionId());

        String cargoName = CargoDisplayInfo.fromInstance(asset).title();
        if (payout > 0) {
            return BuybackResult.success(Component.translatable("message.cargoverse.buyback.sold_with_payout", cargoName, payoutCurrencyName(payoutCurrencyId), payout));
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
            if (match.asset().containerId() == selectedShipId) {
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

            CargoContainerInstance instance = repository.findOwnedById(ownerId, shipId);
            if (instance == null || !instance.isActive() || !instance.hasCargo()) {
                continue;
            }

            String cargoGood = CargoGood.normalize(instance.load().cargoGood());
            if (!sensor.acceptsCargoGood(cargoGood)) {
                continue;
            }

            if (instance.isInvalid() || instance.load().isInvalid()) {
                continue;
            }

            matches.add(new CandidateMatch(candidate.copy(), instance, cargoGood));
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
                                     CargoContainerInstance asset,
                                     String cargoGood) {
        double tradePointMultiplier = level == null
            ? 1.0D
            : TradePointPricingService.currentSellModifier(level,
                effectiveTradePointId(sensor), cargoGood);
        int priceBeforeSignedBonus = applyIntegrity(
            Math.max(0, (int) Math.round(asset.load().baseSellPrice() * tradePointMultiplier)),
            asset
        );
        return safeRound(priceBeforeSignedBonus
            * ManufacturerTradeService.signedSellModifier(level,
                effectiveTradePointId(sensor), asset.ownerId()));
    }

    private static CargoPricePreview buildPricePreview(ServerLevel level,
                                                       ShipIdentifierBlockEntity sensor,
                                                       CargoContainerInstance asset,
                                                       String cargoGood) {
        String tradePointId = effectiveTradePointId(sensor);
        double currentTradePointMultiplier = TradePointPricingService.currentSellModifier(
            level, tradePointId, cargoGood);
        int marketPrice = asset.load().baseSellPrice();
        int priceBeforeSignedBonus = applyIntegrity(
            Math.max(0, (int) Math.round(marketPrice * currentTradePointMultiplier)),
            asset
        );
        int currentPrice = safeRound(
            priceBeforeSignedBonus
                * ManufacturerTradeService.signedSellModifier(level,
                    tradePointId, asset.ownerId()));
        int deltaPercent = marketPrice <= 0 ? 0 : TradePointPricingService.deltaPercent(currentPrice, marketPrice);
        String invalidReason = !asset.load().isInvalid() ? "" : safe(asset.load().invalidReason());
        return new CargoPricePreview(
            CurrencyService.displayName(asset.load().currencyId()),
            currentPrice,
            marketPrice,
            deltaPercent,
            integrityRatio(asset),
            !asset.load().isInvalid(),
            invalidReason
        );
    }

    private static int applyIntegrity(int price, CargoContainerInstance asset) {
        return CargoIntegrityReward.apply(price, integrityRatio(asset));
    }

    private static double integrityRatio(CargoContainerInstance asset) {
        if (asset == null || !asset.hasCargo() || CargoAffixHelper.parseAffixIds(asset.load().affixIdsRaw()).isEmpty()) {
            return -1.0D;
        }
        return asset.load().integrityRatio();
    }

    private static String effectiveTradePointId(ShipIdentifierBlockEntity sensor) {
        if (sensor == null) {
            return "";
        }
        String tradePointId = safe(sensor.getTradePointId());
        return tradePointId;
    }

    private static String payoutCurrencyName(String currencyId) {
        return CurrencyService.displayName(currencyId);
    }

    private static String previewTitle(CargoContainerInstance asset) {
        if (asset != null && !asset.container().displayName().isBlank()) {
            return asset.container().displayName();
        }
        return safe(asset == null ? "" : asset.containerDefinitionId());
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private static int safeRound(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0;
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE
            : (int) Math.round(value);
    }

    private record CandidateMatch(
        CompoundTag candidate,
        CargoContainerInstance asset,
        String cargoGood
    ) {
    }

}
