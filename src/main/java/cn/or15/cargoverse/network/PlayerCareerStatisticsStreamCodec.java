package cn.or15.cargoverse.network;

import cn.or15.cargoverse.player.PlayerCareerStatisticsViewData;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/** Network boundary for the career-statistics section of a profile snapshot. */
final class PlayerCareerStatisticsStreamCodec {
    private PlayerCareerStatisticsStreamCodec() {
    }

    static void write(FriendlyByteBuf buffer,
                      PlayerCareerStatisticsViewData statistics) {
        var totals = statistics.totals();
        buffer.writeLong(totals.totalCarriedUnits());
        buffer.writeDouble(totals.totalTransportMass());
        buffer.writeLong(totals.totalDeliveredUnits());
        buffer.writeDouble(totals.totalDeliveredMass());
        buffer.writeLong(totals.completedLegs());
        buffer.writeDouble(totals.averageCargoLossRatio());
        buffer.writeLong(totals.totalRevenue());
        buffer.writeLong(totals.totalCargoPurchaseSpend());
        buffer.writeLong(totals.netTransportRevenue());
        buffer.writeLong(totals.highestSingleRevenue());
        buffer.writeVarInt(totals.visitedTradePointCount());

        var favorite = statistics.favoriteCargoClass();
        writeText(buffer, favorite.cargoClassId());
        buffer.writeLong(favorite.carriedUnits());
        buffer.writeDouble(favorite.transportMass());

        buffer.writeVarInt(statistics.recentDeliveries().size());
        for (var delivery : statistics.recentDeliveries()) {
            buffer.writeLong(delivery.completedAtEpochMillis());
            writeText(buffer, delivery.cargoGoodId());
            buffer.writeLong(delivery.netProfit());
        }
    }

    static PlayerCareerStatisticsViewData read(FriendlyByteBuf buffer) {
        var totals = new PlayerCareerStatisticsViewData.Totals(
            buffer.readLong(), buffer.readDouble(), buffer.readLong(),
            buffer.readDouble(), buffer.readLong(), buffer.readDouble(),
            buffer.readLong(), buffer.readLong(), buffer.readLong(),
            buffer.readLong(), buffer.readVarInt());
        var favorite = new PlayerCareerStatisticsViewData.FavoriteCargoClass(
            readText(buffer), buffer.readLong(), buffer.readDouble());

        int count = buffer.readVarInt();
        if (count < 0
            || count > PlayerCareerStatisticsViewData.MAX_RECENT_DELIVERIES) {
            throw new IllegalArgumentException(
                "Invalid recent-delivery count: " + count);
        }
        List<PlayerCareerStatisticsViewData.RecentDelivery> recent =
            new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            recent.add(new PlayerCareerStatisticsViewData.RecentDelivery(
                buffer.readLong(), readText(buffer), buffer.readLong()));
        }
        return new PlayerCareerStatisticsViewData(totals, favorite, recent);
    }

    private static void writeText(FriendlyByteBuf buffer, String value) {
        buffer.writeUtf(value, PlayerShippingProfileViewData.MAX_TEXT_LENGTH);
    }

    private static String readText(FriendlyByteBuf buffer) {
        return buffer.readUtf(PlayerShippingProfileViewData.MAX_TEXT_LENGTH);
    }
}
