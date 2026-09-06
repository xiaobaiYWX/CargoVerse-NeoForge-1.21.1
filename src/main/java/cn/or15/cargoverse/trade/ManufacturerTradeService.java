package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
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
        ManufacturerDefinition manufacturer = signedManufacturer(level,
            tradePointId, playerId);
        return manufacturer == null ? 1.0D
            : manufacturer.reputation().signedCourierBonus()
                .buyPriceModifier();
    }

    public static double signedSellModifier(ServerLevel level,
                                            String tradePointId,
                                            UUID playerId) {
        ManufacturerDefinition manufacturer = signedManufacturer(level,
            tradePointId, playerId);
        return manufacturer == null ? 1.0D
            : manufacturer.reputation().signedCourierBonus()
                .sellPriceModifier();
    }

    public static Contribution supplyContribution(ServerLevel level,
                                                   String tradePointId,
                                                   String cargoGoodId,
                                                   int cargoAmount) {
        if (level == null || cargoAmount <= 0) return Contribution.NONE;
        TradePointDefinition tradePoint = TradePointDefinitionResolver.resolve(
            level, tradePointId);
        if (tradePoint.manufacturer() == null) return Contribution.NONE;
        var data = CargoDataReloadListener.INSTANCE.get();
        ManufacturerDefinition manufacturer = data.manufacturer(
            tradePoint.manufacturer()).orElse(null);
        CargoGoodDefinition good = data.good(ResourceLocation.tryParse(
            cargoGoodId)).orElse(null);
        if (manufacturer == null || good == null) return Contribution.NONE;
        double points = manufacturer.reputation().tradeContribution()
            .reputationFor(cargoAmount, good.baseValue(), good.tags());
        return points <= 0.0D ? Contribution.NONE
            : new Contribution(manufacturer.id(), points);
    }

    private static ManufacturerDefinition signedManufacturer(ServerLevel level,
                                                              String tradePointId,
                                                              UUID playerId) {
        if (level == null || playerId == null) return null;
        TradePointDefinition tradePoint = TradePointDefinitionResolver.resolve(
            level, tradePointId);
        if (tradePoint.manufacturer() == null) return null;
        ResourceLocation licensedManufacturer =
            PlayerShippingProfileSavedData.get(level)
                .licenseManufacturer(playerId);
        if (!tradePoint.manufacturer().equals(licensedManufacturer)) return null;
        return CargoDataReloadListener.INSTANCE.get().manufacturer(
            tradePoint.manufacturer()).orElse(null);
    }

    public record Contribution(ResourceLocation manufacturer, double points) {
        public static final Contribution NONE = new Contribution(null, 0.0D);

        public boolean awarded() {
            return manufacturer != null && points > 0.0D;
        }
    }
}
