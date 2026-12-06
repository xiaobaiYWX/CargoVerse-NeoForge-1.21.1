package cn.or15.cargoverse.cargo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoPhysicalRefreshScheduleTest {
    @Test
    void repeatedSmallTradesCollapseIntoOneTrailingRefresh() {
        CargoPhysicalRefreshSchedule schedule = new CargoPhysicalRefreshSchedule();
        long id = 41L;

        for (long tick = 0L; tick <= 36L; tick += 4L) {
            schedule.defer(id, tick,
                CargoPhysicalRefreshService.TRANSACTION_DEBOUNCE_TICKS);
            assertFalse(schedule.isReady(id, tick));
        }

        assertFalse(schedule.isReady(id, 55L));
        assertTrue(schedule.isReady(id, 56L));
        schedule.complete(id);
        assertTrue(schedule.isReady(id, 0L));
    }

    @Test
    void schedulesForDifferentContainersRemainIndependent() {
        CargoPhysicalRefreshSchedule schedule = new CargoPhysicalRefreshSchedule();
        schedule.defer(1L, 20L, 20L);
        schedule.defer(2L, 25L, 20L);

        assertTrue(schedule.isReady(1L, 40L));
        assertFalse(schedule.isReady(2L, 40L));
    }
}
