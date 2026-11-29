package cn.or15.cargoverse.player;

import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData.TradeKind;
import cn.or15.cargoverse.registration.RegistrationPointDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

final class PlayerCareerStatisticsSavedDataTest {
    @Test
    void recordsAllLegMassButOnlyItemCountsAndRanksByCombinedTurnover() {
        UUID player = UUID.randomUUID();
        var data = new PlayerCareerStatisticsSavedData();
        var first = trade("a", 10L);
        var second = trade("b", 30L);
        var refreshedFirst = new RecentNaturalTrade(first.tradePointId(), "Updated station",
            first.dimension(), first.position(), 40L);
        data.recordCompletedLeg(player, 64, 6.4);
        data.recordCompletedLeg(player, 0, 15.0);
        assertEquals(0, data.statistics(player).visitedTradePointCount());

        data.recordTrade(player, first, 1, 60, TradeKind.CARGO_PURCHASE);
        data.recordTrade(player, second, 2, 90, TradeKind.CARGO_SALE);
        data.recordTrade(player, refreshedFirst, 3, 50, TradeKind.CARGO_SALE);
        data.recordTrade(player, trade("c", 50L), 0, 20, TradeKind.VENDING_PURCHASE);

        var restored = PlayerCareerStatisticsSavedData.load(data.save(new CompoundTag(), null), null)
            .statistics(player);
        assertEquals(21.4, restored.totalTransportMass(), 0.001);
        assertEquals(64L, restored.totalCarriedItems());
        assertEquals(2L, restored.completedLegs());
        assertEquals(60L, restored.totalCargoPurchaseSpend());
        assertEquals(140L, restored.totalRevenue());
        assertEquals(3, restored.visitedTradePointCount());
        assertEquals(List.of(trade("c", 50L), refreshedFirst, second), restored.recentVisits());
        assertEquals(new PlayerCareerStatisticsSavedData.StationTotal(
            first.tradePointId(), "Updated station", 3, 110), restored.preferredTradePoint());
    }

    @Test
    void evictsOnlyTheRecentListAndRollsBackTheWholeEntry() {
        UUID player = UUID.randomUUID();
        var data = new PlayerCareerStatisticsSavedData();
        for (int index = 0; index < 10; index++) {
            data.recordTrade(player, trade("station" + index, index), 0, index + 1, TradeKind.CARGO_PURCHASE);
        }
        var before = data.statistics(player);
        assertEquals(10, before.visitedTradePointCount());
        assertEquals(9, before.recentVisits().size());
        assertEquals(trade("station9", 9), before.recentVisits().getFirst());
        assertEquals(trade("station1", 1), before.recentVisits().getLast());
        Runnable rollback = data.compensationFor(player);

        data.recordTrade(player, trade("station0", 11), 0, 100, TradeKind.CARGO_SALE);
        var after = data.statistics(player);
        assertEquals(10, after.visitedTradePointCount());
        assertEquals(101, after.preferredTradePoint().amount());
        assertEquals(trade("station0", 11), after.recentVisits().getFirst());
        rollback.run();

        assertEquals(before, data.statistics(player));
    }

    @Test
    void retiredStatisticsFieldsDoNotInventCurrentTotals() {
        UUID player = UUID.randomUUID();
        var tag = new CompoundTag();
        var row = new CompoundTag();
        row.putUUID("PlayerId", player);
        row.putLong("TotalCarriedUnits", 1003);
        var oldVisits = new ListTag();
        oldVisits.add(StringTag.valueOf("test:old"));
        row.put("VisitedTradePoints", oldVisits);
        var players = new ListTag();
        players.add(row);
        tag.put("Players", players);
        var restored = PlayerCareerStatisticsSavedData.load(tag, null).statistics(player);
        assertEquals(0L, restored.totalCarriedItems());
        assertEquals(0, restored.visitedTradePointCount());
    }

    @Test
    void licenseCancellationDoesNotClearLifetimeStatistics() {
        UUID player = UUID.randomUUID();
        var career = new PlayerCareerStatisticsSavedData();
        var profile = new PlayerShippingProfileSavedData();
        var definition = new RegistrationPointDefinition(
            ResourceLocation.parse("test:registration"), "Terminal", "Contract Agent", "S");

        profile.register(player, "Driver", 100L, "Issuer",
            ResourceLocation.parse("test:manufacturer"), definition);
        career.recordTrade(player, trade("station", 10), 0, 75, TradeKind.CARGO_PURCHASE);
        profile.unregister(player);

        assertEquals(75L, career.statistics(player).totalCargoPurchaseSpend());
        assertEquals(1, career.statistics(player).visitedTradePointCount());
    }

    private static RecentNaturalTrade trade(String id, long time) {
        return new RecentNaturalTrade("test:" + id, id,
            ResourceLocation.withDefaultNamespace("overworld"), BlockPos.ZERO, time);
    }
}
