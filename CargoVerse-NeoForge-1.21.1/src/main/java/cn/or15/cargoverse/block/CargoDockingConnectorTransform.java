package cn.or15.cargoverse.block;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Single source of truth for the connector model-space transform.
 * The angles and rotation order intentionally match BlockModelRotation,
 * which backs the rotations declared in cargo_docking_connector.json.
 */
public final class CargoDockingConnectorTransform {
    public static final float LOCK_ANGLE = 90.0F;
    public static final int LOCK_TURN_TICKS = 12;

    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0D);

    private CargoDockingConnectorTransform() {
    }

    public static Vec3 transformPosition(Direction facing, Vec3 localPosition) {
        Vector3f transformed = new Vector3f(
            (float) localPosition.x - 0.5F,
            (float) localPosition.y - 0.5F,
            (float) localPosition.z - 0.5F
        );
        rotation(facing).transform(transformed);
        return new Vec3(
            transformed.x + 0.5F,
            transformed.y + 0.5F,
            transformed.z + 0.5F
        );
    }

    public static Quaternionf rotation(Direction facing) {
        int x;
        int y;
        switch (facing) {
            case UP -> {
                x = 0;
                y = 0;
            }
            case DOWN -> {
                x = 180;
                y = 0;
            }
            case NORTH -> {
                x = 90;
                y = 0;
            }
            case EAST -> {
                x = 90;
                y = 90;
            }
            case SOUTH -> {
                x = 90;
                y = 180;
            }
            case WEST -> {
                x = 90;
                y = 270;
            }
            default -> throw new IllegalStateException("Unexpected connector facing: " + facing);
        }
        return new Quaternionf().rotateYXZ(-y * DEG_TO_RAD, -x * DEG_TO_RAD, 0.0F);
    }
}
