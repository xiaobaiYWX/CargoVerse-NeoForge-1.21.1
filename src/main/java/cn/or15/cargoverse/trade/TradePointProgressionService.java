package cn.or15.cargoverse.trade;
import net.minecraft.server.level.ServerLevel;
/** Prosperity and constant-work value-based daily activity settlement. */
public final class TradePointProgressionService {
    private TradePointProgressionService() {}
    public static double currentProsperity(ServerLevel level,String id) { return TradePointDayProcessor.recoveredState(level,id).prosperity(); }
    static ProsperityProgress addProsperityExperience(TradePointDefinition config,int level,double experience,double added) {
        int current = Math.max(0,Math.min(config.maxProsperityLevel(),level));
        double remaining = Math.max(0,experience) + Math.max(0,added);
        while (current < config.maxProsperityLevel()) {
            int required = config.prosperityRequirementForNextLevel(current);
            if (required == Integer.MAX_VALUE || remaining < required) break;
            remaining -= required; current++;
        }
        return new ProsperityProgress(current,current >= config.maxProsperityLevel() ? 0 : remaining);
    }
    static ActivityRecovery recoverActivity(double activity,long days,double dailyValue,TradePointDefinition config) {
        if (days <= 0) return new ActivityRecovery(activity,activity,0);
        var a = config.activityConfig();
        double load = Math.max(0,Math.min(a.maxDailyLoad(),dailyValue / a.expectedDailyTradeValue()));
        double first = Math.max(0,Math.min(1,activity + a.responseRate() * (Math.min(1,load) - activity)));
        double retain = 1-a.responseRate();
        double last = first * Math.pow(retain,days-1);
        // Sum the same multiplier for input and output, including every skipped idle day.
        double sum = a.responseRate() == 0 ? days : -Math.expm1(days * Math.log1p(-a.responseRate())) / a.responseRate();
        double productionScale = a.minMultiplier()*days + (a.maxMultiplier()-a.minMultiplier())*first*sum;
        return new ActivityRecovery(last,first,productionScale);
    }
    static double tradeActivityValue(double amount,double baseValue,boolean input,TradePointDefinition config) {
        double value = Math.max(0,amount) * Math.max(0,baseValue) * (input ? config.activityConfig().inputTradeWeight() : config.activityConfig().outputTradeWeight());
        return Double.isFinite(value) ? value : Double.MAX_VALUE;
    }
    record ActivityRecovery(double activity,double firstDayActivity,double productionScale) {}
    record ProsperityProgress(int level,double experience) {}
}
