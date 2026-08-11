package cn.or15.cargoverse.trade;

import net.minecraft.server.level.ServerLevel;

/** Resolves a runtime trade-point instance to its registered data-pack definition. */
public final class TradePointDefinitionResolver {
    private TradePointDefinitionResolver() {}

    public static TradePointDefinition resolve(ServerLevel level, String tradePointId) {
        String registered = TradePointRegistrationService.registeredDefinitionId(level, tradePointId);
        return TradePointDefinitionReloadListener.INSTANCE.get(registered.isBlank() ? tradePointId : registered);
    }
}
