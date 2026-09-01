package cn.or15.cargoverse.worldui.slider;

import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.action.WorldUiActionRegistry;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WorldUiSliderSetTest {
    private static final ResourceLocation DEFINITION =
        ResourceLocation.parse("cargoverse:test_sliders");
    private static final ResourceLocation ACTION =
        ResourceLocation.parse("cargoverse:test_amount");

    @Test
    void registrationPublishesComponentOwnedHighlightStyle() {
        WorldUiSliderInstance slider = WorldUiSliderComponents.HORIZONTAL
            .instance("amount", 16.0D, 1.0D, 100.0D, 1.0D);
        WorldUiSliderSet<WorldUiController> set = WorldUiSliderSet.builder(
                DEFINITION, WorldUiController.class)
            .slider(slider, ACTION, controller -> 1.0D,
                (player, controller, value) -> true)
            .build();
        WorldUiSliderRegistry sliders = new WorldUiSliderRegistry();

        set.register(sliders, new WorldUiActionRegistry());

        WorldUiSliderSpec spec = sliders.get(new WorldUiSliderRegistry.Key(
            DEFINITION, "amount")).orElseThrow();
        assertEquals(ACTION, spec.actionId());
        assertEquals(2.0D, spec.hoverOutlineThickness(), 1.0E-8D);
        assertEquals(0.125D / 16.0D, spec.hoverOutlineOutward(), 1.0E-8D);
        assertThrows(IllegalStateException.class,
            () -> set.register(sliders, new WorldUiActionRegistry()));
    }
}
