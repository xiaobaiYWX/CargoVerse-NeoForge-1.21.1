package cn.or15.cargoverse.player;

import cn.or15.cargoverse.registration.RegistrationPointDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class PlayerCareerStatisticsSavedDataTest {
    @Test
    void accumulatesLifetimeShippingStatisticsAndPersistsThem() {
        UUID playerId = UUID.randomUUID();
        PlayerCareerStatisticsSavedData data =
            new PlayerCareerStatisticsSavedData();

        data.recordCargoPurchase(playerId, "cargoverse:origin", 120L);
        data.recordCompletedLeg(playerId, "cargoverse:origin",
            "cargoverse:destination", "raw_resource", 10L, 2.5D, 1.5D);
        data.recordCargoDelivery(playerId, "cargoverse:destination",
            "cargoverse:raw_resource/iron", 9L, 2.5D, 200L, 90L,
            1_700_000_000_000L);
        data.recordCargoDelivery(playerId, "cargoverse:destination",
            "cargoverse:raw_resource/iron", 2L, 2.5D, 30L, 20L,
            1_700_000_001_000L);

        var restored = PlayerCareerStatisticsSavedData.load(
            data.save(new CompoundTag(), null), null).statistics(playerId);
        assertEquals(10L, restored.totalCarriedUnits());
        assertEquals(25.0D, restored.totalTransportMass());
        assertEquals(11L, restored.totalDeliveredUnits());
        assertEquals(27.5D, restored.totalDeliveredMass());
        assertEquals(1L, restored.completedLegs());
        assertEquals(230L, restored.totalRevenue());
        assertEquals(120L, restored.totalCargoPurchaseSpend());
        assertEquals(110L, restored.netTransportRevenue());
        assertEquals(1.5D, restored.totalLostUnits());
        assertEquals(0.15D, restored.averageCargoLossRatio());
        assertEquals(200L, restored.highestSingleRevenue());
        assertEquals(2, restored.visitedTradePointCount());
        assertEquals("raw_resource", restored.favoriteCargoClassId());
        assertEquals(10L,
            restored.favoriteCargoClassTotal().carriedUnits());
        assertEquals(25.0D,
            restored.favoriteCargoClassTotal().transportMass());
        assertEquals(2, restored.recentDeliveries().size());
        assertEquals(1_700_000_001_000L,
            restored.recentDeliveries().getFirst().completedAtEpochMillis());
        assertEquals("cargoverse:raw_resource/iron",
            restored.recentDeliveries().getFirst().cargoGoodId());
        assertEquals(10L,
            restored.recentDeliveries().getFirst().netProfit());
        assertEquals(110L,
            restored.recentDeliveries().get(1).netProfit());
    }

    @Test
    void favoriteCargoClassUsesUnitsThenMassAndFixedClassOrder() {
        UUID playerId = UUID.randomUUID();
        PlayerCareerStatisticsSavedData data =
            new PlayerCareerStatisticsSavedData();

        data.recordCompletedLeg(playerId, "test:a", "test:b",
            "agriculture", 5L, 1.0D, 0.0D);
        data.recordCompletedLeg(playerId, "test:b", "test:c",
            "raw_resource", 5L, 2.0D, 0.0D);
        assertEquals("raw_resource",
            data.statistics(playerId).favoriteCargoClassId());

        data.recordCompletedLeg(playerId, "test:c", "test:d",
            "agriculture", 1L, 1.0D, 0.0D);
        assertEquals("agriculture",
            data.statistics(playerId).favoriteCargoClassId());
    }

    @Test
    void compensationRestoresThePreviousPlayerRow() {
        UUID playerId = UUID.randomUUID();
        PlayerCareerStatisticsSavedData data =
            new PlayerCareerStatisticsSavedData();
        data.recordCargoPurchase(playerId, "cargoverse:origin", 20L);
        Runnable compensation = data.compensationFor(playerId);

        data.recordCargoDelivery(playerId, "cargoverse:destination",
            "cargoverse:general_supplies/test", 4L, 3.0D, 50L, 30L,
            1_700_000_000_000L);
        compensation.run();

        var statistics = data.statistics(playerId);
        assertEquals(20L, statistics.totalCargoPurchaseSpend());
        assertEquals(0L, statistics.totalRevenue());
        assertEquals(1, statistics.visitedTradePointCount());
        assertEquals(0, statistics.recentDeliveries().size());
    }

    @Test
    void licenseCancellationDoesNotClearLifetimeStatistics() {
        UUID playerId = UUID.randomUUID();
        PlayerCareerStatisticsSavedData career =
            new PlayerCareerStatisticsSavedData();
        PlayerShippingProfileSavedData profile =
            new PlayerShippingProfileSavedData();
        RegistrationPointDefinition definition =
            new RegistrationPointDefinition(
                ResourceLocation.parse("test:registration"), "Terminal",
                "Contract Agent", "S", null, List.of(), 0);

        profile.register(playerId, "Driver", 100L, "Issuer",
            ResourceLocation.parse("test:manufacturer"), definition);
        career.recordCargoPurchase(playerId, "test:trade_point", 75L);

        profile.unregister(playerId);

        assertEquals(75L,
            career.statistics(playerId).totalCargoPurchaseSpend());
        assertEquals(1,
            career.statistics(playerId).visitedTradePointCount());
    }
}
