package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.client.effect.animation.NavigationGuideCogAnimation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NavigationGuideCogAnimationTest {
    @Test void stoppedCogRetainsCreatesHalfToothOffset() {
        assertEquals(22.5F, NavigationGuideCogAnimation.angleDegrees(1234.5F, 0, 22.5F));
        assertEquals(0, NavigationGuideCogAnimation.angleDegrees(1234.5F, 0, 0));
    }

    @Test void oppositeAdjacentSpeedsStayMeshedAtBothPositionParities() {
        for (float offset : new float[]{0, 22.5F}) {
            for (float speed : new float[]{-128, -64, 0, 64, 128}) {
                for (float time : new float[]{0, 1, 137.5F, 20000.25F}) {
                    float guide = NavigationGuideCogAnimation.angleDegrees(time, speed, offset);
                    float neighbour = NavigationGuideCogAnimation.angleDegrees(time, -speed, 22.5F - offset);
                    float teethPhase = ((guide + neighbour) % 45.0F + 45.0F) % 45.0F;
                    assertEquals(22.5F, teethPhase, 0.001F);
                }
            }
        }
    }

    @Test void untrackedInitialPhaseMatchesCreatesSharedClock() {
        assertEquals(214.5F, NavigationGuideCogAnimation.angleDegrees(10, 64, 22.5F));
        assertEquals(-169.5F, NavigationGuideCogAnimation.angleDegrees(10, -64, 22.5F));
        assertEquals(22.5F, NavigationGuideCogAnimation.angleDegrees(10, 0, 22.5F));
    }
}
