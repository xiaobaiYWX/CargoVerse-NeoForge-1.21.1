package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldUiPullLeverTest {
    @Test void leverTravelsAlongTheRailThenReturnsBeforeBecomingInteractive() {
        var lever = WorldUiButtonComponents.PULL_LEVER;
        var animation = lever.animation();
        assertTrue(animation.pressSeconds() < animation.releaseSeconds());
        assertEquals(1, WorldUiButtonPressCurve.progress(animation.pressSeconds(), animation));
        assertTrue(WorldUiButtonPressCurve.progress(0.6, animation) > 0);
        assertEquals(0, WorldUiButtonPressCurve.progress(animation.totalSeconds(), animation));
        assertTrue(animation.cooldownTicks() >= Math.ceil(animation.totalSeconds() * 20));
        assertEquals(ResourceLocation.withDefaultNamespace("block.iron_trapdoor.open"), animation.pressSound());
        assertNotNull(lever.baseModel());
        assertEquals(4, animation.actionDelayTicks());
        assertEquals(1, WorldUiButtonComponents.NORMAL.component().animation().actionDelayTicks());
        assertEquals(0, new WorldUiButtonAnimationSpec(0.04, 0.08, 0).actionDelayTicks());
        assertEquals(1, lever.localPressDirection().dot(lever.modelFrame().localDown()));
    }

    @Test void cooldownBelongsToTheControllerAndButtonAndUnlocksAtTheExactTick() {
        var definition = ResourceLocation.parse("cargoverse:lever_test");
        var builder = WorldUiButtonSet.builder(definition, WorldUiController.class);
        WorldUiButtonComponents.PULL_LEVER.instance("lever").install(builder,
            ResourceLocation.parse("cargoverse:lever_press"), (ctx, controller) -> WorldUiActionResult.success());
        var spec = builder.build().buttons().getFirst();
        var owner = controller(); var replacement = controller();
        var cooldowns = new WorldUiButtonCooldowns();
        assertTrue(cooldowns.tryPress(owner, spec, 100));
        assertFalse(cooldowns.tryPress(owner, spec, 100));
        assertFalse(cooldowns.tryPress(owner, spec, 113));
        assertTrue(cooldowns.tryPress(replacement, spec, 101));
        assertTrue(cooldowns.tryPress(owner, spec, 114));
        assertTrue(cooldowns.tryPress(owner, spec, 0));
    }

    private static WorldUiController controller() {
        return new WorldUiController() {
            public boolean isWorldUiStructureValid() { return true; }
            public WorldUiTargetSnapshot worldUiTargetSnapshot() { throw new UnsupportedOperationException(); }
        };
    }
}
