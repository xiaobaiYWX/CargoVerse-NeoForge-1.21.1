package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.TradePointTerminalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Public trade-point facade and wire snapshot types. */
public final class TradePointEconomyHelper {
    private TradePointEconomyHelper() {}

    public static List<TradePointEconomySavedData.SaleSlot> saleSlots(ServerLevel level, String tradePointId) {
        return TradePointDynamicStateService.get(level, tradePointId).saleSlots();
    }

    public static int maximumListCount(ServerLevel level, String tradePointId) {
        return TradePointDynamicStateService.get(level, tradePointId).maximumListCount();
    }

    public static double currentBuyModifier(ServerLevel level, String tradePointId,
                                            String cargoDefinitionId, String cargoType) {
        return TradePointPricingService.currentBuyModifier(level, tradePointId, cargoType);
    }

    public static double currentSellModifier(ServerLevel level, String tradePointId,
                                             String cargoDefinitionId, String cargoType) {
        return TradePointPricingService.currentSellModifier(level, tradePointId, cargoType);
    }

    public static double shopPriceModifier(ServerLevel level, String tradePointId, String cargoType) {
        return TradePointPricingService.shopPriceModifier(level, tradePointId, cargoType);
    }

    public static int deltaPercent(double current, double previous) {
        return TradePointPricingService.deltaPercent(current, previous);
    }

    public static double currentProsperity(ServerLevel level, String tradePointId) {
        return TradePointDayProcessor.recoveredState(level, tradePointId).prosperity();
    }

    public static int initialListCount(ServerLevel level, String tradePointId) {
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        return definition.listCountForLevel(TradePointDayProcessor.recoveredState(level, tradePointId).prosperityLevel());
    }

    public static double outputCargoUnits(ServerLevel level, String tradePointId, String cargoType) {
        return TradePointInventoryService.outputUnits(level, tradePointId, cargoType);
    }

    public static boolean consumeOutputCargoUnits(ServerLevel level, String tradePointId,
                                                  String cargoType, int requiredUnits) {
        return TradePointInventoryService.consumeOutputUnits(level, tradePointId, cargoType, requiredUnits);
    }

    public static boolean consumeOutputCargoUnits(ServerLevel level, String tradePointId,
                                                  Map<String, Long> requiredUnitsByCargoType) {
        return TradePointInventoryService.consumeOutputUnits(level, tradePointId, requiredUnitsByCargoType);
    }

    public static TradePointDefinition definition(ServerLevel level, String tradePointId) {
        return tradePointDefinition(level, tradePointId);
    }

    public static boolean advanceTradeDays(ServerLevel level, String tradePointId, int days) {
        return TradePointDayProcessor.advanceTradeDays(level, tradePointId, days);
    }

    public static TradePointSnapshot snapshot(ServerLevel level, String tradePointId) {
        TradePointDefinition definition = tradePointDefinition(level, tradePointId);
        TradePointEconomySavedData.TradePointState state = TradePointDayProcessor.recoveredState(level, tradePointId);
        int nextRequirement = definition.prosperityRequirementForNextLevel(state.prosperityLevel());
        int recentTradeCount = Arrays.stream(state.recentDailyTradeCounts()).sum();
        long ticksPerDay = Math.max(1L, definition.ticksPerDay());
        long dayProgress = Math.floorMod(level.getGameTime(), ticksPerDay);
        long ticksToNextDay = dayProgress == 0L ? ticksPerDay : ticksPerDay - dayProgress;
        List<SupplyEntry> inputs = new ArrayList<>();
        definition.consumedResources().forEach((type, resource) -> {
            if (resource.inventory().enabled()) inputs.add(new SupplyEntry(type,
                TradePointInventoryService.inputUnits(state, type), resource.inventory().max()));
        });
        List<SupplyEntry> outputs = new ArrayList<>();
        definition.outputResources().forEach((type, resource) -> outputs.add(new SupplyEntry(type,
            TradePointInventoryService.outputUnits(state, type), resource.stockMax())));
        int listCount = definition.listCountForLevel(state.prosperityLevel());
        return new TradePointSnapshot(definition.displayName(), state.prosperityLevel(),
            state.prosperityExperience(), nextRequirement, state.activity(), recentTradeCount,
            ticksToNextDay, ticksPerDay, listCount, listCount, List.copyOf(inputs), List.copyOf(outputs),
            List.copyOf(definition.outputResources().keySet()), List.copyOf(definition.consumedResources().keySet()));
    }

    public static void registerDefinition(ServerLevel level, String tradePointId,
                                          String tradePointDefinitionId, BlockPos pos) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data != null) data.registerTradePoint(TradePointIds.effective(tradePointId), tradePointDefinitionId,
            level.dimension().location().toString(), pos);
    }

    public static void unregisterDefinition(ServerLevel level, String tradePointId, BlockPos pos) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data != null) data.unregisterTradePoint(TradePointIds.effective(tradePointId),
            level.dimension().location().toString(), pos);
    }

    public static String registeredDefinitionId(ServerLevel level, String tradePointId) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        return data == null || !isTradePointActive(level, tradePointId)
            ? "" : data.definitionIdFor(TradePointIds.effective(tradePointId));
    }

    public static boolean isTradePointActive(ServerLevel level, String tradePointId) {
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return false;
        String effectiveId = TradePointIds.effective(tradePointId);
        TradePointEconomySavedData.TradePointRegistration registration = data.registrationFor(effectiveId);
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

    public static void recordPurchase(ServerLevel level, String tradePointId,
                                      String cargoDefinitionId, String cargoType, int tradeValue) {
        TradePointTransactionService.recordPurchase(level, tradePointId, cargoType, tradeValue);
    }

    public static void recordSale(ServerLevel level, String tradePointId, String cargoDefinitionId,
                                  String cargoType, int tradeValue) {
        TradePointTransactionService.recordSale(level, tradePointId, cargoType, tradeValue, 0, 0);
    }

    public static void recordSale(ServerLevel level, String tradePointId, String cargoDefinitionId,
                                  String cargoType, int tradeValue, int tradePointExperience) {
        TradePointTransactionService.recordSale(level, tradePointId, cargoType, tradeValue, tradePointExperience, 0);
    }

    public static void recordSale(ServerLevel level, String tradePointId, String cargoDefinitionId,
                                  String cargoType, int tradeValue, int tradePointExperience, int cargoUnits) {
        TradePointTransactionService.recordSale(level, tradePointId, cargoType, tradeValue,
            tradePointExperience, cargoUnits);
    }

    public static void recordShopSale(ServerLevel level, String tradePointId,
                                      String cargoType, int tradeValue, int units) {
        TradePointTransactionService.recordShopSale(level, tradePointId, cargoType, tradeValue, units);
    }

    static TradePointDefinition tradePointDefinition(ServerLevel level, String tradePointId) {
        String definitionId = "";
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data != null && isTradePointActive(level, tradePointId))
            definitionId = data.definitionIdFor(TradePointIds.effective(tradePointId));
        return TradePointDefinitionReloadListener.INSTANCE.get(definitionId.isBlank() ? tradePointId : definitionId);
    }

    public record SupplyEntry(String cargoType, double supply, double maxSupply) {}

    public record TradePointSnapshot(
        String displayName, int prosperityLevel, double prosperityExperience, int nextProsperityExperience,
        double activity, int recentTradeCount, long ticksToNextDay, long ticksPerDay,
        int initialListCount, int displayCount, List<SupplyEntry> supplyEntries,
        List<SupplyEntry> outputCargoUnitsEntries, List<String> outputResources, List<String> consumedResources
    ) {
        public static TradePointSnapshot empty(String displayName, int prosperityLevel, double activity) {
            return new TradePointSnapshot(displayName == null ? "" : displayName, Math.max(0, prosperityLevel),
                0.0D, Integer.MAX_VALUE, Math.max(0.0D, activity), 0, 0L,
                TradePointDefinition.DEFAULT_TICKS_PER_DAY, TradePointDefinition.DEFAULT_INITIAL_LIST_COUNT,
                TradePointDefinition.DEFAULT_INITIAL_LIST_COUNT, List.of(), List.of(), List.of(), List.of());
        }
    }
}
