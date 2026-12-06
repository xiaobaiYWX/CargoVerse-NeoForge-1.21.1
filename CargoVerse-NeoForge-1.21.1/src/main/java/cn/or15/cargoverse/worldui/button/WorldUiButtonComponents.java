package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Catalog of reusable physical button packages. */
public final class WorldUiButtonComponents {
    private static final WorldUiButtonAnimationSpec MOMENTARY =
        new WorldUiButtonAnimationSpec(0.04D, 0.08D, 1.0D);

    /** 3x2 MCpx momentary button that depresses and automatically returns. */
    public static final WorldUiDirectionalButtonComponent NORMAL =
        new WorldUiDirectionalButtonComponent(component(
            "normal", 3, 2, 3.0D, 2.0D,
            new Vec3(0.0D, -1.0D, 0.0D)));

    /** 2x4 MCpx two-position switch retaining its server-owned state. */
    public static final WorldUiToggleComponent TOGGLE_SWITCH =
        new WorldUiToggleComponent(model("toggle_switch/base"),
            model("toggle_switch/handle"), 2, 4, 2.0D, 4.0D,
            new WorldUiToggleAnimationSpec(new Vec3(8.0D, 1.0D, 9.0D),
                Direction.Axis.X, -22.5D, 22.5D, 0.15D),
            new WorldUiButtonModelFrame(new Vec3(8.0D, 0.0D, 9.0D),
                new Vec3(1.0D, 0.0D, 0.0D),
                new Vec3(0.0D, 0.0D, 1.0D),
                new Vec3(0.0D, 1.0D, 0.0D),
                1.0D, WorldUiButtonHighlightStyle.THIN.clearanceMcpx()));

    /** 4x3 MCpx momentary button with four colors and a centered label. */
    public static final WorldUiLargeButtonComponent LARGE_BUTTON =
        new WorldUiLargeButtonComponent(largeButtonModels(),
            4, 3, 4.0D, 3.0D, new Vec3(0.0D, -1.0D, 0.0D), MOMENTARY,
            new Vec3(8.0D, 1.02D, 8.5D), 3.5D, 2.0D,
            WorldUiButtonModelFrame.horizontal(
                new Vec3(8.0D, 0.0D, 8.5D), 1.0D));

    /** Fixed rails with a fast pull and an automatic return. */
    public static final WorldUiButtonComponent PULL_LEVER = new WorldUiButtonComponent(
        model("pull_lever/handle"), 6, 7, 6.0D, 7.0D,
        new Vec3(0, 0, -1), new Vec3(8, 0, 7.5),
        new WorldUiButtonAnimationSpec(0.2D, 0.5D, 5.5D, 14,
            ResourceLocation.withDefaultNamespace("block.iron_trapdoor.open"), false),
        new WorldUiButtonModelFrame(new Vec3(8, 0, 7.5),
            new Vec3(-1, 0, 0), new Vec3(0, 0, -1), new Vec3(0, 1, 0),
            // Hit the rail tops; the moving handle remains above this fixed plane.
            0.5D, 0.05D), model("pull_lever/base"));

    public static final WorldUiButtonComponent WAREHOUSE_PAGE_PREVIOUS =
        embeddedComponent("warehouse_information_cabinet/page_previous", 16, 16,
            3.0D, 2.0D, new Vec3(0.0D, 0.0D, 1.0D),
            warehouseFrame(new Vec3(-10.5D, 22.5D, 5.0D)));
    public static final WorldUiButtonComponent WAREHOUSE_PAGE_NEXT =
        embeddedComponent("warehouse_information_cabinet/page_next", 16, 16,
            3.0D, 2.0D, new Vec3(0.0D, 0.0D, 1.0D),
            warehouseFrame(new Vec3(-5.5D, 22.5D, 5.0D)));

    private static final List<WorldUiButtonComponent> MOMENTARY_COMPONENTS = List.of(
        NORMAL.component(), PULL_LEVER,
        WAREHOUSE_PAGE_PREVIOUS, WAREHOUSE_PAGE_NEXT);

    public static List<ResourceLocation> modelLocations() {
        List<ResourceLocation> models = new ArrayList<>();
        MOMENTARY_COMPONENTS.stream().map(WorldUiButtonComponent::model)
            .forEach(models::add);
        MOMENTARY_COMPONENTS.stream().map(WorldUiButtonComponent::baseModel)
            .filter(java.util.Objects::nonNull).forEach(models::add);
        models.addAll(TOGGLE_SWITCH.models());
        models.addAll(LARGE_BUTTON.modelLocations());
        return List.copyOf(models);
    }

    private static WorldUiButtonComponent component(
        String modelPath, int canvasWidth, int canvasHeight,
        double worldWidthMcpx, double worldHeightMcpx, Vec3 pressDirection) {
        return new WorldUiButtonComponent(model(modelPath),
            canvasWidth, canvasHeight, worldWidthMcpx, worldHeightMcpx,
            pressDirection, new Vec3(8.0D, 0.0D, 8.0D), MOMENTARY,
            WorldUiButtonModelFrame.horizontal(
                new Vec3(8.0D, 0.0D, 8.0D), 1.0D));
    }

    private static WorldUiButtonComponent embeddedComponent(
        String modelPath, int canvasWidth, int canvasHeight,
        double worldWidthMcpx, double worldHeightMcpx, Vec3 pressDirection,
        WorldUiButtonModelFrame modelFrame) {
        return new WorldUiButtonComponent(model(modelPath), canvasWidth,
            canvasHeight, worldWidthMcpx, worldHeightMcpx, pressDirection,
            modelFrame.referenceCenterMcpx(), MOMENTARY, modelFrame);
    }

    private static WorldUiButtonModelFrame warehouseFrame(Vec3 centerMcpx) {
        return new WorldUiButtonModelFrame(centerMcpx,
            new Vec3(-1.0D, 0.0D, 0.0D),
            new Vec3(0.0D, -1.0D, 0.0D),
            new Vec3(0.0D, 0.0D, -1.0D),
            0.01D, WorldUiButtonHighlightStyle.THIN.clearanceMcpx());
    }

    private static ResourceLocation model(String modelPath) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "block/world_ui/button/" + modelPath);
    }

    private static Map<WorldUiLargeButtonColor, ResourceLocation>
        largeButtonModels() {
        EnumMap<WorldUiLargeButtonColor, ResourceLocation> models =
            new EnumMap<>(WorldUiLargeButtonColor.class);
        for (WorldUiLargeButtonColor color : WorldUiLargeButtonColor.values()) {
            models.put(color, model("large_button/" + color.serializedName()));
        }
        return models;
    }

    private WorldUiButtonComponents() {
    }
}
