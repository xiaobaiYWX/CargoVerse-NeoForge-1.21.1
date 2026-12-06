package cn.or15.cargoverse.network;

import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData;
import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData.StationTotal;
import cn.or15.cargoverse.player.PlayerCareerStatisticsViewData;
import cn.or15.cargoverse.player.RecentNaturalTrade;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/** Network boundary for the career-statistics section of a profile snapshot. */
final class PlayerCareerStatisticsStreamCodec {
    private PlayerCareerStatisticsStreamCodec() {
    }

    static void write(FriendlyByteBuf buffer, PlayerCareerStatisticsViewData statistics) {
        var totals = statistics.totals();
        buffer.writeDouble(totals.totalTransportMass());
        buffer.writeVarLong(totals.totalCarriedItems());
        buffer.writeVarLong(totals.completedLegs());
        buffer.writeVarLong(totals.totalCargoPurchaseSpend());
        buffer.writeVarLong(totals.totalRevenue());
        buffer.writeVarInt(totals.visitedTradePointCount());

        var preferred = statistics.preferredTradePoint();
        buffer.writeBoolean(preferred != null);
        if (preferred != null) {
            buffer.writeUtf(preferred.tradePointId(), TradePointIds.MAX_LENGTH);
            buffer.writeUtf(preferred.name(), RecentNaturalTrade.MAX_NAME_LENGTH);
            buffer.writeVarInt(preferred.prosperityLevel());
            buffer.writeVarLong(preferred.amount());
        }

        buffer.writeVarInt(statistics.recentVisits().size());
        for (var trade : statistics.recentVisits()) {
            buffer.writeUtf(trade.tradePointId(), TradePointIds.MAX_LENGTH);
            buffer.writeUtf(trade.stationName(), RecentNaturalTrade.MAX_NAME_LENGTH);
            buffer.writeResourceLocation(trade.dimension());
            buffer.writeBlockPos(trade.position());
            buffer.writeLong(trade.completedAtEpochMillis());
        }
    }

    static PlayerCareerStatisticsViewData read(FriendlyByteBuf buffer) {
        var totals = new PlayerCareerStatisticsViewData.Totals(
            buffer.readDouble(), buffer.readVarLong(), buffer.readVarLong(),
            buffer.readVarLong(), buffer.readVarLong(), buffer.readVarInt());
        StationTotal preferred = buffer.readBoolean() ? new StationTotal(
            buffer.readUtf(TradePointIds.MAX_LENGTH), buffer.readUtf(RecentNaturalTrade.MAX_NAME_LENGTH),
            buffer.readVarInt(), buffer.readVarLong()) : null;

        int count = buffer.readVarInt();
        if (count < 0 || count > PlayerCareerStatisticsSavedData.MAX_RECENT_VISITS) {
            throw new IllegalArgumentException("Invalid recent-visit count: " + count);
        }
        List<RecentNaturalTrade> visits = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            visits.add(new RecentNaturalTrade(
                buffer.readUtf(TradePointIds.MAX_LENGTH),
                buffer.readUtf(RecentNaturalTrade.MAX_NAME_LENGTH),
                buffer.readResourceLocation(), buffer.readBlockPos(), buffer.readLong()));
        }
        return new PlayerCareerStatisticsViewData(totals, preferred, visits);
    }
}
