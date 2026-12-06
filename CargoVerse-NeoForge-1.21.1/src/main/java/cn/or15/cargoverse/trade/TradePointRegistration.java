package cn.or15.cargoverse.trade;

import net.minecraft.core.BlockPos;
import java.util.LinkedHashMap;
import java.util.Map;

public record TradePointRegistration(String definitionId, String dimensionId, BlockPos pos,
                                     Map<String, TradePointModuleBinding> modules) {
    public TradePointRegistration {
        modules = Map.copyOf(new LinkedHashMap<>(modules));
    }
}
