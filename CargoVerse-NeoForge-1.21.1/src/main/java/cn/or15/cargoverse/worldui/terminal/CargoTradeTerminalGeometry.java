package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.button.WorldUiButtonComponents;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonColor;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderInstance;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Shared model-pixel transforms for cargo trade terminals; contains no terminal actions or state. */
public final class CargoTradeTerminalGeometry {
    static final WorldUiLargeButtonInstance SCAN_BUTTON = WorldUiButtonComponents.LARGE_BUTTON.instance(
        "scan_cargo", WorldUiLargeButtonColor.GREY, Component.literal("SCAN"));
    private static final Vec3 PANEL_PIVOT = new Vec3(26, 12, 6);
    private static final double PANEL_ANGLE = -22.5;
    private static final Vec3 BLOCK_PIVOT = new Vec3(.5, 0, .5);

    static SurfaceAnchor panel(BlockPos pos, Direction facing, String id,
                               double x, double y, double z, double width, double height) {
        return anchor(pos, facing, id, rotate(new Vec3(x, y, z), PANEL_PIVOT, PANEL_ANGLE),
            new Vec3(-1, 0, 0), vector(new Vec3(0, 0, -1), PANEL_ANGLE),
            vector(new Vec3(0, 1, 0), PANEL_ANGLE), width, height, (int) (width * 8), (int) (height * 8));
    }

    static Vec3 world(Vec3 raw, BlockPos pos, Direction facing) {
        return facingPoint(rotate(raw, PANEL_PIVOT, PANEL_ANGLE).scale(1d / 16), facing)
            .add(Vec3.atLowerCornerOf(pos));
    }

    static SurfaceAnchor anchor(BlockPos pos, Direction facing, String id, Vec3 origin,
                                Vec3 right, Vec3 down, Vec3 normal, double width, double height,
                                int canvasWidth, int canvasHeight) {
        return new SurfaceAnchor(pos, id,
            facingPoint(origin.scale(1d / 16), facing).add(Vec3.atLowerCornerOf(pos)),
            facingVector(right, facing), facingVector(down, facing), facingVector(normal, facing),
            width / 16, height / 16, canvasWidth, canvasHeight, facing);
    }

    static Vec3 rotate(Vec3 point, Vec3 pivot, double degrees) {
        return pivot.add(vector(point.subtract(pivot), degrees));
    }

    static Vec3 vector(Vec3 value, double degrees) {
        double angle = Math.toRadians(degrees), cosine = Math.cos(angle), sine = Math.sin(angle);
        return new Vec3(value.x, value.y * cosine - value.z * sine, value.y * sine + value.z * cosine);
    }

    /** Rotate a block-local point around the controller centre, retaining its height. */
    public static Vec3 facingPoint(Vec3 point, Direction facing) {
        return BLOCK_PIVOT.add(facingVector(point.subtract(BLOCK_PIVOT), facing));
    }

    /** Move mirrored instrument positions without mirroring text or component model axes. */
    static java.util.List<SurfaceAnchor> mirrorX(java.util.List<SurfaceAnchor> surfaces, BlockPos pos, Direction facing) {
        Vec3 axis = facingVector(new Vec3(1, 0, 0), facing);
        Vec3 centre = Vec3.atCenterOf(pos);
        return surfaces.stream().map(anchor -> {
            Vec3 opposite = anchor.origin().add(anchor.right().scale(anchor.worldWidth()));
            Vec3 origin = opposite.add(axis.scale(2 * centre.subtract(opposite).dot(axis)));
            return new SurfaceAnchor(pos, anchor.surfaceId(), origin, anchor.right(), anchor.down(), anchor.normal(),
                anchor.worldWidth(), anchor.worldHeight(), anchor.canvasWidth(), anchor.canvasHeight(), anchor.interactionFace());
        }).toList();
    }

    /** The angled fascia carries the confirmation lever and the scan button below it. */
    static void addFasciaControls(List<SurfaceAnchor> surfaces, BlockPos pos, Direction facing, boolean player,
                                  WorldUiButtonInstance lever) {
        double z = player ? 10 : 16;
        Vec3 right = facingVector(new Vec3(-1, 0, 0), facing);
        Vec3 down = facingVector(vector(new Vec3(0, -1, 0), 22.5), facing);
        Vec3 normal = facingVector(vector(new Vec3(0, 0, -1), 22.5), facing);
        surfaces.add(lever.place(pos, fasciaCenter(pos, facing, 22.5, z), right, down, normal, facing));
        surfaces.add(SCAN_BUTTON.place(pos, fasciaCenter(pos, facing, 17.5, z), right, down, normal, facing));
    }

    private static Vec3 fasciaCenter(BlockPos pos, Direction facing, double height, double z) {
        Vec3 center = rotate(new Vec3(5, height, z - .001), new Vec3(5.7, 16, z), 22.5);
        return facingPoint(center.scale(1d / 16), facing).add(Vec3.atLowerCornerOf(pos));
    }

    /** The space between SET and the readouts on the player's sloped panel. */
    static SurfaceAnchor areaVisibilityToggle(BlockPos pos, Direction facing, double z) {
        return PlayerCargoTerminalWorldUi.AREA_VISIBILITY_TOGGLE.place(pos,
            world(new Vec3(24.75, 12.001, z), pos, facing),
            facingVector(new Vec3(-1, 0, 0), facing),
            facingVector(vector(new Vec3(0, 0, -1), PANEL_ANGLE), facing),
            facingVector(vector(new Vec3(0, 1, 0), PANEL_ANGLE), facing), facing);
    }

    /** Mirror the fixed track footprint before deriving the value-dependent thumb hit plane. */
    static SurfaceAnchor amountSlider(BlockPos pos, Direction facing, WorldUiSliderInstance slider,
                                      double value, boolean mirrored) {
        Vec3 right = facingVector(new Vec3(-1, 0, 0), facing);
        Vec3 down = facingVector(vector(new Vec3(0, 0, -1), PANEL_ANGLE), facing);
        Vec3 normal = facingVector(vector(new Vec3(0, 1, 0), PANEL_ANGLE), facing);
        Vec3 origin = world(new Vec3(29, 12.001, 8.25), pos, facing);
        if (mirrored) {
            Vec3 axis = facingVector(new Vec3(1, 0, 0), facing);
            Vec3 end = origin.add(right.scale(slider.trackLengthMcpx() / 16));
            origin = end.add(axis.scale(2 * Vec3.atCenterOf(pos).subtract(end).dot(axis)));
        }
        return slider.place(pos, origin, right, down, normal, facing, value);
    }

    static Vec3 facingVector(Vec3 value, Direction facing) {
        return switch (facing) {
            case EAST -> new Vec3(-value.z, value.y, value.x);
            case SOUTH -> new Vec3(-value.x, value.y, -value.z);
            case WEST -> new Vec3(value.z, value.y, -value.x);
            default -> value;
        };
    }

    private CargoTradeTerminalGeometry() {}
}
