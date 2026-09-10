package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoGoodSnapshot;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class CargoTradeCareerStatisticsTest {
    @Test
    void translatesAPartialDeliveryUsingTheActualAllocatedCost() {
        UUID playerId = UUID.randomUUID();
        PlayerCareerStatisticsSavedData statistics =
            new PlayerCareerStatisticsSavedData();
        CargoGoodSnapshot good = new CargoGoodSnapshot(
            "test:raw_resource/iron", "Iron", 2.0D, 10, 0.0D, 0.0D,
            100.0D, "", "[]");
        CargoLoad before = new CargoLoad(good, 10, 100.0D,
            new CompoundTag(), "test:coin/value", 100, 1L,
            "active", "", 0L);
        CargoLoad after = new CargoLoad(good, 4, 100.0D,
            new CompoundTag(), "test:coin/value", 40, 1L,
            "active", "", 0L);
        var leg = new PlayerShippingStyleSavedData.CompletedLeg(
            "test:origin", "test:destination", "raw_resource", 10L,
            2.0D, 1.0D);

        CargoTradeCareerStatistics.recordDelivery(statistics, playerId, leg,
            "test:destination", before, after, 6L, 90L, 1000L);

        var result = statistics.statistics(playerId);
        assertEquals(10L, result.totalCarriedUnits());
        assertEquals(6L, result.totalDeliveredUnits());
        assertEquals(90L, result.totalRevenue());
        assertEquals(30L, result.recentDeliveries().getFirst().netProfit());
    }
}
