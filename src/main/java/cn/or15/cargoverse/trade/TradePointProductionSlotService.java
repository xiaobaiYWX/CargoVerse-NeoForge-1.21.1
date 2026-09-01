package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.trade.production.TradePointProductionLayout;
import net.minecraft.server.level.ServerLevel;

/** Server-authoritative mutations for the five ordered production-line slots. */
public final class TradePointProductionSlotService {
    public enum Result { ADDED, REMOVED, ALREADY_ASSIGNED, NO_LINE, INVALID }

    public static Result toggle(ServerLevel level, String tradePointId,
                                int slot, String selectedLineKey) {
        String id = TradePointIds.effective(tradePointId);
        if (slot < 0 || slot >= TradePointProductionLayout.SLOT_COUNT
            || (!TradePointIds.DEFAULT.equals(id)
                && !TradePointRegistrationService.isActive(level, id))) return Result.INVALID;
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return Result.INVALID;
        TradePointState state = TradePointDayProcessor.recoveredState(level, id);
        var layout = state.productionLayout();
        String current = layout.lineSlots().get(slot);
        if (!current.isEmpty()) {
            data.put(state.withProductionLayout(layout.withSlot(slot, "")));
            return Result.REMOVED;
        }
        String key = selectedLineKey == null ? "" : selectedLineKey.trim();
        if (key.isEmpty() || layout.selectedLines().stream()
            .noneMatch(line -> TradePointProductionLayout.lineKey(line).equals(key))) {
            return Result.NO_LINE;
        }
        if (layout.slotIndexOf(key).isPresent()) return Result.ALREADY_ASSIGNED;
        data.put(state.withProductionLayout(layout.withSlot(slot, key)));
        return Result.ADDED;
    }

    private TradePointProductionSlotService() {
    }
}
