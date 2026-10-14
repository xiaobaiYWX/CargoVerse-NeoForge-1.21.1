package cn.or15.cargoverse.navigation;

import net.createmod.catnip.animation.LerpedFloat;
import net.minecraft.util.Mth;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NavigationGuidePointerTest {
    @Test void rearBoundaryFollowsTheShortestAngularPath() {
        var pointer = LerpedFloat.angular().startWithValue(179);
        pointer.chase(-179, 0.8D, LerpedFloat.Chaser.EXP);
        pointer.tickChaser();
        assertTrue(Math.abs(Mth.wrapDegrees(pointer.getValue() - 179)) < 2);
        assertTrue(Math.abs(Mth.wrapDegrees(pointer.getValue(0.5F) - 179)) < 1);
        for (int tick = 0; tick < 20; tick++) pointer.tickChaser();
        assertEquals(0, Mth.wrapDegrees(pointer.getValue() + 179), 0.001F);
    }

    @Test void clearingDestinationSmoothlyReturnsPointerToFront() {
        var pointer = LerpedFloat.angular().startWithValue(90);
        pointer.chase(0, 0.8D, LerpedFloat.Chaser.EXP);
        pointer.tickChaser();
        assertTrue(pointer.getValue() > 0 && pointer.getValue() < 90);
        for (int tick = 0; tick < 20; tick++) pointer.tickChaser();
        assertEquals(0, pointer.getValue(), 0.001F);
    }
}
