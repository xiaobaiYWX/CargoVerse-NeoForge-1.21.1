package cn.or15.cargoverse.trade;
import net.minecraft.server.level.ServerLevel;
/** Queries the current prosperity of a natural trade point. */
public final class TradePointProgressionService {
    private TradePointProgressionService() {}
    public static double currentProsperity(ServerLevel level,String id) { return TradePointDayProcessor.recoveredState(level,id).prosperity(); }
}
