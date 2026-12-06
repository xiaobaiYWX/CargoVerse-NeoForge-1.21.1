package cn.or15.cargoverse.player;

import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData.TradeKind;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class PlayerCareerStatisticsViewDataTest {
    @Test
    void mapAndStatisticsReadDifferentLengthsOfTheSameVisitHistory() {
        UUID player = UUID.randomUUID();
        var career = new PlayerCareerStatisticsSavedData();
        for (int index = 0; index < 5; index++) {
            var station = new RecentNaturalTrade("test:" + index, "Station " + index,
                ResourceLocation.withDefaultNamespace("overworld"), BlockPos.ZERO, index);
            career.recordTrade(player, station, index, 100 + index, TradeKind.CARGO_PURCHASE);
        }
        var statistics = career.statistics(player);
        var view = PlayerCareerStatisticsViewData.from(statistics, statistics.preferredTradePoint());

        assertEquals(5, view.totals().visitedTradePointCount());
        assertEquals(5, view.recentVisits().size());
        assertEquals(view.recentVisits().subList(0, 3), view.recentNaturalTrades());
        assertEquals("Station 4", view.preferredTradePoint().name());
        assertEquals(104, view.preferredTradePoint().amount());
    }
}
