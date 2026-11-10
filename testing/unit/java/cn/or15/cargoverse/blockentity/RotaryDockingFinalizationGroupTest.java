package cn.or15.cargoverse.blockentity;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class RotaryDockingFinalizationGroupTest {
    @Test
    void failedGroupCannotReturnToMainLocked() {
        RotaryDockingConstraintController main = new RotaryDockingConstraintController(null);
        RotaryDockingConstraintController subordinate = new RotaryDockingConstraintController(null);
        var group = new RotaryDockingAlignmentCoordinator.FinalizationGroup(
            main, List.of(main, subordinate));

        group.rejectAll();

        assertFalse(group.committed(main));
        assertEquals(RotaryDockingAlignmentCoordinator.FinalizationGroup.State.MAIN_FAILED,
            group.state());
    }

    @Test
    void lockedMainFailureRejectsEveryPendingSubordinate() {
        RotaryDockingConstraintController main = new RotaryDockingConstraintController(null);
        RotaryDockingConstraintController slow = new RotaryDockingConstraintController(null);
        var group = new RotaryDockingAlignmentCoordinator.FinalizationGroup(
            main, List.of(main, slow));

        assertTrue(group.committed(main));
        assertEquals(RotaryDockingAlignmentCoordinator.FinalizationGroup.State.MAIN_LOCKED,
            group.state());
        group.aborted(main);

        assertEquals(RotaryDockingAlignmentCoordinator.FinalizationGroup.State.MAIN_FAILED,
            group.state());
        assertTrue(slow.consumeFinalRejection());
        assertFalse(group.committed(slow));
    }
}
