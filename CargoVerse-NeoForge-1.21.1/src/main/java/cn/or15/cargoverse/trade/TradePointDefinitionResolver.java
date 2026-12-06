package cn.or15.cargoverse.trade;

import net.minecraft.server.level.ServerLevel;

import java.util.Optional;

/** Resolves a runtime trade-point instance to its registered data-pack definition. */
public final class TradePointDefinitionResolver {
    private TradePointDefinitionResolver() {}

    public static TradePointDefinition resolve(ServerLevel level, String tradePointId) {
        return resolveBound(level, tradePointId).orElseThrow(() ->
            new IllegalStateException("Trade point is not bound to a loaded definition: "
                + TradePointIds.normalize(tradePointId)));
    }

    public static Optional<TradePointDefinition> resolveBound(
        ServerLevel level, String tradePointId) {
        String registered = TradePointRegistrationService.registeredDefinitionId(
            level, tradePointId);
        if (registered.isBlank()) return Optional.empty();
        net.minecraft.resources.ResourceLocation id =
            net.minecraft.resources.ResourceLocation.tryParse(registered);
        return id == null ? Optional.empty() : Optional.ofNullable(
            cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE
                .snapshot().tradePoints().get(id));
    }
}
