package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.TradePointTerminalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Owns persisted trade-point registration and validates its terminal anchor. */
public final class TradePointRegistrationService {
    private TradePointRegistrationService() {}

    public static void register(ServerLevel level, String tradePointId, String definitionId, BlockPos pos) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data != null) data.registerTradePoint(TradePointIds.effective(tradePointId), definitionId,
            level.dimension().location().toString(), pos);
    }

    public static void unregister(ServerLevel level, String tradePointId, BlockPos pos) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data != null) data.unregisterTradePoint(TradePointIds.effective(tradePointId),
            level.dimension().location().toString(), pos);
    }

    public static String registeredDefinitionId(ServerLevel level, String tradePointId) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        return data == null || !isActive(level, tradePointId)
            ? "" : data.definitionIdFor(TradePointIds.effective(tradePointId));
    }

    public static boolean isActive(ServerLevel level, String tradePointId) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return false;
        String effectiveId = TradePointIds.effective(tradePointId);
        TradePointRegistration registration = data.registrationFor(effectiveId);
        if (registration == null || registration.definitionId().isBlank()
            || !level.dimension().location().toString().equals(registration.dimensionId())) return false;
        BlockPos pos = registration.pos();
        if (pos == null || !level.isLoaded(pos)) return true;
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof TradePointTerminalBlockEntity terminal
            && effectiveId.equals(terminal.effectiveTradePointId())) return true;
        data.unregisterTradePoint(effectiveId, registration.dimensionId(), pos);
        return false;
    }
}
