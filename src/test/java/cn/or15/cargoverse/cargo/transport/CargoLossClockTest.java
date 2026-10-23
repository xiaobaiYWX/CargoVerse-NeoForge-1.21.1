package cn.or15.cargoverse.cargo.transport;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class CargoLossClockTest {
    private final CargoLossSchedule schedule = new CargoLossSchedule(100, 20, 10);

    @Test void firstLossWaitsForFullIntervalAfterProtection() {
        var clock = schedule.start(50);
        assertEquals(100, clock.settle(149, 100).remainingAmount());
        assertEquals(100, clock.settle(150, 100).remainingAmount());
        assertEquals(100, clock.settle(169, 100).remainingAmount());
        assertEquals(90, clock.settle(170, 100).remainingAmount());
        assertEquals(80, clock.settle(190, 100).remainingAmount());
    }

    @Test void repeatedSettlementDoesNotRepeatLoss() {
        var first = schedule.start(0).settle(140, 100);
        assertEquals(80, first.remainingAmount());
        var repeat = first.clock().settle(140, first.remainingAmount());
        assertEquals(0, repeat.lostAmount());
        assertEquals(80, repeat.remainingAmount());
    }

    @Test void chunkUnloadCatchUpIsBoundedAndCannotOverflow() {
        var first = schedule.start(0).settle(Long.MAX_VALUE, Integer.MAX_VALUE);
        assertEquals(0, first.remainingAmount());
        assertEquals(Integer.MAX_VALUE, first.lostAmount());
        assertEquals(0, first.clock().settle(Long.MAX_VALUE, 0).lostAmount());
    }

    @Test void partialWithdrawalDoesNotRefreshClock() {
        var first = schedule.start(0).settle(120, 100);
        var next = first.clock().settle(140, first.remainingAmount() - 20);
        assertEquals(60, next.remainingAmount());
        assertEquals(0, next.clock().refreshedAt());
    }

    @Test void replenishmentSettlesOldLossBeforeRefreshingWholeLoad() {
        var refreshed = schedule.start(0).replenish(140, 100, 1, 101);
        assertEquals(81, refreshed.remainingAmount());
        assertEquals(20, refreshed.lostAmount());
        assertEquals(140, refreshed.clock().refreshedAt());
        assertEquals(81, refreshed.clock().settle(259, 81).remainingAmount());
        assertEquals(71, refreshed.clock().settle(260, 81).remainingAmount());
    }

    @Test void fullLossDoesNotHarmTheNewSupplyRetroactively() {
        var refreshed = schedule.start(0).replenish(1_000, 7, 5, 10);
        assertEquals(7, refreshed.lostAmount());
        assertEquals(5, refreshed.remainingAmount());
    }

    @Test void failedOrZeroReplenishmentCannotMutateTheClock() {
        var clock = schedule.start(0);
        assertThrows(IllegalArgumentException.class, () -> clock.replenish(120, 100, 0, 200));
        assertThrows(IllegalArgumentException.class, () -> clock.replenish(120, 100, 20, 100));
        assertEquals(0, clock.refreshedAt());
        assertEquals(0, clock.settledIntervals());
        assertThrows(ArithmeticException.class, () -> clock.replenish(0, Integer.MAX_VALUE, 1, Integer.MAX_VALUE));
    }

    @Test void saveReloadRestoresProgressWithoutRefreshingProtection() {
        var first = schedule.start(0).settle(120, 100);
        var reloaded = CargoLossClock.load(first.clock().save());
        assertEquals(first.clock(), reloaded);
        assertEquals(90, reloaded.settle(120, 90).remainingAmount());
        assertEquals(80, reloaded.settle(140, 90).remainingAmount());
    }

    @Test void validatesSchedulesTimesAndPersistedFields() {
        assertThrows(IllegalArgumentException.class, () -> new CargoLossSchedule(-1, 20, 1));
        assertThrows(IllegalArgumentException.class, () -> new CargoLossSchedule(1, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new CargoLossSchedule(1, 20, 0));
        assertThrows(IllegalArgumentException.class, () -> schedule.start(-1));
        assertThrows(IllegalArgumentException.class, () -> schedule.start(10).settle(9, 1));
        var settled = schedule.start(0).settle(140, 100);
        assertThrows(IllegalArgumentException.class, () -> settled.clock().settle(120, 80));
        var invalid = settled.clock().save(); invalid.remove("RefreshedAt");
        assertThrows(IllegalArgumentException.class, () -> CargoLossClock.load(invalid));
    }

    @Test void zeroProtectionStillWaitsOneInterval() {
        var clock = new CargoLossSchedule(0, 20, 3).start(0);
        assertEquals(5, clock.settle(19, 5).remainingAmount());
        assertEquals(2, clock.settle(20, 5).remainingAmount());
        assertEquals(0, clock.settle(40, 5).remainingAmount());
    }
}
