package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.ItemCargoOption;
import cn.or15.cargoverse.cargo.data.ManufacturerDefinition;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/** Manufacturer-specific reputation and signed-courier trade policy. */
public final class ManufacturerTradeService {
    private ManufacturerTradeService() {
    }

    public static double signedBuyModifier(ServerLevel level,
                                           String tradePointId,
                                           UUID playerId) {
        ManufacturerDefinition.ReputationLevel reputationLevel = signedReputationLevel(level,
            tradePointId, playerId);
        return reputationLevel == null ? 1.0D
            : reputationLevel.buyPriceModifier();
    }

    public static double signedSellModifier(ServerLevel level,
                                            String tradePointId,
                                            UUID playerId) {
        ManufacturerDefinition.ReputationLevel reputationLevel = signedReputationLevel(level,
            tradePointId, playerId);
        return reputationLevel == null ? 1.0D
            : reputationLevel.sellPriceModifier();
    }

    public static Contribution supplyContribution(ServerLevel level,
                                                   String tradePointId,
                                                   String cargoGoodId,
                                                   double cargoAmount) {
        if (level == null || cargoAmount <= 0) return Contribution.NONE;
        TradePointDefinition tradePoint = TradePointDefinitionResolver.resolve(
            level, tradePointId);
        if (tradePoint.manufacturer() == null) return Contribution.NONE;
        var data = CargoDataReloadListener.INSTANCE.get();
        ManufacturerDefinition manufacturer = data.manufacturer(
            tradePoint.manufacturer()).orElse(null);
        ItemCargoOption good = data.good(ResourceLocation.tryParse(
            cargoGoodId)).orElse(null);
        var fluid = data.fluid(ResourceLocation.tryParse(cargoGoodId)).orElse(null);
        if (manufacturer == null || good == null && fluid == null) return Contribution.NONE;
        double points = manufacturer.reputation().tradeContribution()
            .reputationFor(cargoAmount, TradePointPricingService.baseUnitPrice(level, tradePointId, cargoGoodId, true), good != null ? good.cargoClass() : CargoClass.LIQUID);
        return points <= 0.0D ? Contribution.NONE
            : new Contribution(manufacturer.id(), points);
    }

    static void recordDiscovery(CargoTradeTransaction transaction,
                                ServerLevel level, String tradePointId,
                                UUID playerId, String checkpoint) {
        ResourceLocation manufacturer = manufacturerAtTradePoint(level,
            tradePointId);
        if (manufacturer == null) return;
        PlayerShippingProfileSavedData profiles =
            PlayerShippingProfileSavedData.get(level);
        boolean previouslyDiscovered = profiles.hasDiscoveredManufacturer(
            playerId, manufacturer);
        transaction.apply(checkpoint,
            () -> profiles.discoverManufacturer(playerId, manufacturer),
            previouslyDiscovered ? () -> {}
                : () -> profiles.removeDiscoveredManufacturer(playerId,
                    manufacturer));
    }

    static void recordDiscovery(ServerLevel level, String tradePointId,
                                UUID playerId) {
        ResourceLocation manufacturer = manufacturerAtTradePoint(level,
            tradePointId);
        if (manufacturer != null) {
            PlayerShippingProfileSavedData.get(level)
                .discoverManufacturer(playerId, manufacturer);
        }
    }

    /** Returns the manufacturer assigned to a usable trade point, if any. */
    private static ResourceLocation manufacturerAtTradePoint(ServerLevel level,
                                                             String tradePointId) {
        if (level == null) return null;
        ResourceLocation manufacturer = TradePointDefinitionResolver.resolve(
            level, tradePointId).manufacturer();
        if (manufacturer == null) return null;
        return CargoDataReloadListener.INSTANCE.get()
            .manufacturer(manufacturer).isPresent() ? manufacturer : null;
    }

    private static ManufacturerDefinition.ReputationLevel signedReputationLevel(
        ServerLevel level, String tradePointId, UUID playerId) {
        if (level == null || playerId == null) return null;
        TradePointDefinition tradePoint = TradePointDefinitionResolver.resolve(
            level, tradePointId);
        if (tradePoint.manufacturer() == null) return null;
        ResourceLocation licensedManufacturer =
            PlayerShippingProfileSavedData.get(level)
                .licenseManufacturer(playerId);
        if (!tradePoint.manufacturer().equals(licensedManufacturer)) return null;
        ManufacturerDefinition manufacturer = CargoDataReloadListener.INSTANCE.get()
            .manufacturer(tradePoint.manufacturer()).orElse(null);
        if (manufacturer == null) return null;
        double reputation = PlayerShippingProfileSavedData.get(level)
            .manufacturerReputation(playerId, manufacturer.id());
        return manufacturer.reputation().levelFor(reputation);
    }

    public record Contribution(ResourceLocation manufacturer, double points) {
        public static final Contribution NONE = new Contribution(null, 0.0D);

        public boolean awarded() {
            return manufacturer != null && points > 0.0D;
        }
    }
}
