package cn.or15.cargoverse.registration;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.ManufacturerDefinition;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointDefinitionResolver;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;

/** Reads license terms from the station bound to the terminal. */
public final class RegistrationPointResolver {
    private RegistrationPointResolver() {}

    public static Optional<Resolved> resolve(ServerLevel level, String tradePointId) {
        var station = TradePointDefinitionResolver.resolveBound(level, tradePointId).orElse(null);
        if (station == null || station.registration() == null || station.manufacturer() == null) {
            return Optional.empty();
        }
        return CargoDataReloadListener.INSTANCE.get().manufacturer(station.manufacturer())
            .map(manufacturer -> new Resolved(manufacturer, station.registration()));
    }

    public record Resolved(ManufacturerDefinition manufacturer, RegistrationPointDefinition definition) {
        public boolean available(ServerLevel level, String tradePointId) {
            return TradePointDayProcessor.recoveredState(level, tradePointId).prosperityLevel()
                >= definition.minProsperityLevel();
        }
    }
}
