package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldUiButtonComponentTest {
    @Test
    void normalButtonInstallsItsOwnGeometryAndAnimation() {
        var component = WorldUiButtonComponents.NORMAL.component();
        var builder = WorldUiButtonSet.builder(
            ResourceLocation.parse("cargoverse:component_test"),
            WorldUiController.class);
        component.install(builder, "normal", WorldUiButtonDirection.UP,
            ResourceLocation.parse("cargoverse:component_test/press"),
            (context, controller) -> WorldUiActionResult.success());
        var button = builder.build().buttons().getFirst();

        assertEquals(3, button.canvasWidth());
        assertEquals(2, button.canvasHeight());
        assertEquals(component.animation(), button.animation());
        assertEquals(0.125D, button.hoverOutlineThickness(), 1.0E-9D);
        assertEquals(0.125D / 16.0D, button.hoverOutlineOutward(), 1.0E-9D);
        assertEquals(3.0D / 16.0D, component.worldWidth());
        assertEquals(2.0D / 16.0D, component.worldHeight());
        assertEquals(-1.0D, component.localPressDirection().y);
    }

    @Test
    void namedInstanceRetainsComponentAndInstallsItsButtonId() {
        var instance = WorldUiButtonComponents.NORMAL.instance("confirm",
            WorldUiButtonDirection.RIGHT);
        var builder = WorldUiButtonSet.builder(
            ResourceLocation.parse("cargoverse:instance_test"),
            WorldUiController.class);
        instance.install(builder,
            ResourceLocation.parse("cargoverse:instance_test/press"),
            (context, controller) -> WorldUiActionResult.success());

        assertEquals(WorldUiButtonComponents.NORMAL.component(),
            instance.component());
        assertEquals(WorldUiButtonDirection.RIGHT, instance.direction());
        assertEquals("confirm", builder.build().buttons().getFirst().surfaceId());
        assertEquals(2, builder.build().buttons().getFirst().canvasWidth());
        assertEquals(3, builder.build().buttons().getFirst().canvasHeight());
    }

    @Test
    void horizontalArrowRotatesAndRecentersItsHitPlane() {
        var instance = WorldUiButtonComponents.NORMAL.instance("next",
            WorldUiButtonDirection.RIGHT);
        var anchor = instance.place(net.minecraft.core.BlockPos.ZERO,
            new net.minecraft.world.phys.Vec3(8.0D / 16.0D, 0.0D,
                8.0D / 16.0D),
            new net.minecraft.world.phys.Vec3(1.0D, 0.0D, 0.0D),
            new net.minecraft.world.phys.Vec3(0.0D, 0.0D, 1.0D),
            new net.minecraft.world.phys.Vec3(0.0D, 1.0D, 0.0D),
            net.minecraft.core.Direction.UP);

        assertEquals(7.0D / 16.0D, anchor.origin().x, 1.0E-9D);
        assertEquals(6.5D / 16.0D, anchor.origin().z, 1.0E-9D);
        assertEquals(1.0D / 16.0D, anchor.origin().y, 1.0E-9D);
        assertEquals(2.0D / 16.0D, anchor.worldWidth(), 1.0E-9D);
        assertEquals(3.0D / 16.0D, anchor.worldHeight(), 1.0E-9D);
        assertEquals(2, anchor.canvasWidth());
        assertEquals(3, anchor.canvasHeight());
    }

    @Test
    void normalButtonAlwaysReturnsToRestAfterOnePress() {
        var animation = WorldUiButtonComponents.NORMAL.component().animation();
        assertTrue(WorldUiButtonPressCurve.progress(
            animation.pressSeconds(), animation) > 0.99D);
        assertEquals(0.0D, WorldUiButtonPressCurve.progress(
            animation.totalSeconds(), animation));
        assertEquals(0.0D, WorldUiButtonPressCurve.progress(
            animation.totalSeconds() + 1.0D, animation));
    }

    @Test
    void toggleSwitchPackagesPersistentGeometryModelsAndAngles() {
        var component = WorldUiButtonComponents.TOGGLE_SWITCH;
        var instance = component.instance("power");
        var builder = WorldUiButtonSet.builder(
            ResourceLocation.parse("cargoverse:toggle_test"),
            WorldUiController.class);
        instance.install(builder,
            ResourceLocation.parse("cargoverse:toggle_test/power"),
            (context, controller) -> WorldUiActionResult.success());
        var button = builder.build().buttons().getFirst();

        assertEquals(2, button.canvasWidth());
        assertEquals(4, button.canvasHeight());
        assertEquals(0.0D, button.animation().modelTravelMcpx());
        assertEquals(0.125D, button.hoverOutlineThickness(), 1.0E-9D);
        assertEquals(2.625D / 16.0D, button.hoverOutlineOutward(), 1.0E-9D);
        assertEquals(2, component.models().size());
        assertEquals(-22.5D, component.animation().offAngleDegrees());
        assertEquals(22.5D, component.animation().onAngleDegrees());
        assertEquals(8.0D, component.animation().pivotMcpx().x);
        assertEquals(1.0D, component.animation().pivotMcpx().y);
        assertEquals(9.0D, component.animation().pivotMcpx().z);
    }

    @Test
    void largeButtonPackagesFourColorsLabelAndMomentaryAnimation() {
        var component = WorldUiButtonComponents.LARGE_BUTTON;
        var models = java.util.Arrays.stream(WorldUiLargeButtonColor.values())
            .map(component::model).collect(java.util.stream.Collectors.toSet());
        var registeredModels = WorldUiButtonComponents.modelLocations();
        var instance = component.instance("start", WorldUiLargeButtonColor.GREEN,
            Component.literal("START"));
        var builder = WorldUiButtonSet.builder(
            ResourceLocation.parse("cargoverse:large_button_test"),
            WorldUiController.class);
        instance.install(builder,
            ResourceLocation.parse("cargoverse:large_button_test/start"),
            (context, controller) -> WorldUiActionResult.success());
        var button = builder.build().buttons().getFirst();

        assertEquals(4, models.size());
        assertTrue(registeredModels.containsAll(models));
        assertEquals(registeredModels.size(),
            new java.util.HashSet<>(registeredModels).size());
        assertEquals(4, button.canvasWidth());
        assertEquals(3, button.canvasHeight());
        assertEquals(1.0D, button.animation().modelTravelMcpx());
        assertEquals(0.125D, button.hoverOutlineThickness(), 1.0E-9D);
        assertEquals(0.125D / 16.0D, button.hoverOutlineOutward(), 1.0E-9D);
        assertEquals("START", instance.label().getString());
        assertEquals(WorldUiLargeButtonColor.GREEN, instance.color());
        assertThrows(IllegalArgumentException.class, () -> component.instance(
            "empty", WorldUiLargeButtonColor.GREY, Component.empty()));
        assertThrows(IllegalArgumentException.class, () -> component.instance(
            "long", WorldUiLargeButtonColor.RED,
            Component.literal("12345678901234567")));
    }
}
