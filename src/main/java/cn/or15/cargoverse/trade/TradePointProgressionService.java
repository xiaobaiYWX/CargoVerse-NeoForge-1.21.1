package cn.or15.cargoverse.trade;

import net.minecraft.server.level.ServerLevel;

import java.util.Arrays;

/** Owns prosperity and activity-window progression. */
public final class TradePointProgressionService {

    private TradePointProgressionService() {
    }

    public static double currentProsperity(ServerLevel level, String tradePointId) {
        return TradePointDayProcessor.recoveredState(level, tradePointId).prosperity();
    }

    public static int initialListCount(ServerLevel level, String tradePointId) {
        TradePointDefinition definition = TradePointEconomyHelper.tradePointDefinition(level, tradePointId);
        return definition.listCountForLevel(
            TradePointDayProcessor.recoveredState(level, tradePointId).prosperityLevel());
    }

    static ProsperityProgress addProsperityExperience(
        TradePointDefinition definition,
        int level,
        double experience,
        double addedExperience
    ) {
        int currentLevel = Math.max(0, Math.min(definition.maxProsperityLevel(), level));
        double currentExperience = Math.max(0.0D, experience) + Math.max(0.0D, addedExperience);
        while (currentLevel < definition.maxProsperityLevel()) {
            int required = definition.prosperityRequirementForNextLevel(currentLevel);
            if (required == Integer.MAX_VALUE || currentExperience < required) break;
            currentExperience -= required;
            currentLevel++;
        }
        if (currentLevel >= definition.maxProsperityLevel()) currentExperience = 0.0D;
        return new ProsperityProgress(currentLevel, currentExperience);
    }

    static ActivityRecovery recoverActivity(
        double activity,
        int[] recentDailyTradeCounts,
        long elapsedDays,
        int pendingTradeCount,
        TradePointDefinition definition
    ) {
        int[] recoveredCounts = appendDailyTradeCounts(recentDailyTradeCounts, elapsedDays, pendingTradeCount);
        int windowDays = Math.max(1, recoveredCounts.length);
        int capacity = Math.max(1, definition.expectedDailyTrades() * windowDays);
        long firstDayTradeCount = Math.max(0, pendingTradeCount);
        for (int i = 1; i < recentDailyTradeCounts.length; i++) {
            firstDayTradeCount += Math.max(0, recentDailyTradeCounts[i]);
        }
        double firstDayActual = clamp01(firstDayTradeCount / (double) capacity);
        double firstDayActivity = stepActivity(activity, firstDayActual, definition.activityStep());
        double recoveredActivity = activityAfterDays(
            activity, recentDailyTradeCounts, elapsedDays, firstDayTradeCount, capacity, definition.activityStep()
        );
        return new ActivityRecovery(recoveredActivity, firstDayActivity, recoveredCounts);
    }

    static int[] normalizedRecentTradeCounts(int[] source, int windowDays) {
        int size = Math.max(1, windowDays);
        int[] out = new int[size];
        if (source == null || source.length == 0) return out;
        int copy = Math.min(source.length, out.length);
        System.arraycopy(source, source.length - copy, out, out.length - copy, copy);
        return out;
    }

    private static double activityAfterDays(
        double activity,
        int[] recentDailyTradeCounts,
        long elapsedDays,
        long firstDayTradeCount,
        int capacity,
        double step
    ) {
        if (elapsedDays <= 0L) return clamp01(activity);
        double safeStep = clamp01(step);
        double retain = 1.0D - safeStep;
        double recovered = Math.pow(retain, elapsedDays) * clamp01(activity);
        int windowDays = Math.max(1, recentDailyTradeCounts.length);
        int activeWindowDays = (int) Math.min(elapsedDays, windowDays);
        long rollingTradeCount = Math.max(0L, firstDayTradeCount);
        for (int windowDay = 1; windowDay <= activeWindowDays; windowDay++) {
            double actual = clamp01(rollingTradeCount / (double) Math.max(1, capacity));
            recovered += safeStep * Math.pow(retain, elapsedDays - windowDay) * actual;
            if (windowDay < windowDays) rollingTradeCount -= Math.max(0, recentDailyTradeCounts[windowDay]);
        }
        return clamp01(recovered);
    }

    private static int[] appendDailyTradeCounts(int[] source, long days, int firstDayCount) {
        int[] out = source == null || source.length == 0 ? new int[1] : source.clone();
        long safeDays = Math.max(0L, days);
        if (safeDays <= 0L) return out;
        int shift = (int) Math.min(safeDays, out.length);
        if (shift >= out.length) Arrays.fill(out, 0);
        else {
            System.arraycopy(out, shift, out, 0, out.length - shift);
            Arrays.fill(out, out.length - shift, out.length, 0);
        }
        long firstDayIndex = safeDays - 1L;
        if (firstDayIndex < out.length) out[out.length - 1 - (int) firstDayIndex] = Math.max(0, firstDayCount);
        return out;
    }

    private static double stepActivity(double activity, double actual, double step) {
        double safeStep = clamp01(step);
        return clamp01(activity + safeStep * (clamp01(actual) - activity));
    }

    private static double clamp01(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    record ActivityRecovery(double activity, double firstDayActivity, int[] recentDailyTradeCounts) {
    }

    record ProsperityProgress(int level, double experience) {
    }
}
