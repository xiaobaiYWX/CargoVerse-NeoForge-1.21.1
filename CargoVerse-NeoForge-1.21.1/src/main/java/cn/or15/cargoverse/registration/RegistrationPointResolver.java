package cn.or15.cargoverse.registration;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;

/** Resolves the registration contract selected by a terminal's trade-point binding. */
public final class RegistrationPointResolver {
    private RegistrationPointResolver() {}

    public static Optional<Resolved> resolve(ServerLevel level, String tradePointId) {
        String id = tradePointId == null ? "" : tradePointId.trim();
        if (id.isBlank()) return Optional.empty();
        var binding = TradePointRegistrationService.moduleBinding(level, id,
            RegistrationPointDefinition.MODULE);
        if (binding == null) return Optional.empty();
        ResourceLocation definitionId = binding.definition();
        int minimumProsperity = binding.minProsperityLevel();
        var definition = CargoDataReloadListener.INSTANCE.snapshot()
            .registrationPoints().get(definitionId);
        return definition == null ? Optional.empty()
            : Optional.of(new Resolved(definition, minimumProsperity));
    }

    public record Resolved(RegistrationPointDefinition definition,
                           int minimumProsperityLevel) {
        public boolean available(ServerLevel level, String tradePointId) {
            String id = tradePointId == null ? "" : tradePointId.trim();
            return !id.isBlank() && TradePointDayProcessor.recoveredState(level, id)
                .prosperityLevel() >= minimumProsperityLevel;
        }
    }
}
