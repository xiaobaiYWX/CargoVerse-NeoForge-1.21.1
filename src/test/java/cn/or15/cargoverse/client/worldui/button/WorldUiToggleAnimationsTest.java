package cn.or15.cargoverse.client.worldui.button;

import cn.or15.cargoverse.worldui.button.WorldUiButtonComponents;
import cn.or15.cargoverse.worldui.button.WorldUiButtonKey;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorldUiToggleAnimationsTest {
    private static final WorldUiButtonKey KEY = new WorldUiButtonKey(
        ResourceLocation.parse("minecraft:overworld"),
        ResourceLocation.parse("cargoverse:toggle_test"),
        BlockPos.ZERO, "power", "power");

    @AfterEach
    void clearAnimations() {
        WorldUiToggleAnimations.clear();
    }

    @Test
    void stateChangeRotatesAroundTheFullAuthoredRange() {
        var spec = WorldUiButtonComponents.TOGGLE_SWITCH.animation();
        long start = 1_000_000_000L;
        assertEquals(-22.5D,
            WorldUiToggleAnimations.angleAt(KEY, false, spec, start));
        assertEquals(-22.5D,
            WorldUiToggleAnimations.angleAt(KEY, true, spec, start));
        assertEquals(0.0D,
            WorldUiToggleAnimations.angleAt(KEY, true, spec,
                start + 75_000_000L), 1.0E-6D);
        assertEquals(22.5D,
            WorldUiToggleAnimations.angleAt(KEY, true, spec,
                start + 150_000_000L), 1.0E-6D);
    }

    @Test
    void secondInteractionReturnsToTheOffAngle() {
        var spec = WorldUiButtonComponents.TOGGLE_SWITCH.animation();
        long start = 1_000_000_000L;
        WorldUiToggleAnimations.angleAt(KEY, false, spec, start);
        WorldUiToggleAnimations.angleAt(KEY, true, spec, start);
        WorldUiToggleAnimations.angleAt(KEY, true, spec,
            start + 150_000_000L);
        assertEquals(22.5D,
            WorldUiToggleAnimations.angleAt(KEY, false, spec,
                start + 150_000_000L), 1.0E-6D);
        assertEquals(-22.5D,
            WorldUiToggleAnimations.angleAt(KEY, false, spec,
                start + 300_000_000L), 1.0E-6D);
    }
}
