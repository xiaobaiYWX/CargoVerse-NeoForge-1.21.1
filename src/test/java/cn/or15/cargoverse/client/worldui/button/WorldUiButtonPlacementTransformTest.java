package cn.or15.cargoverse.client.worldui.button;

import cn.or15.cargoverse.worldui.button.WorldUiButtonComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorldUiButtonPlacementTransformTest {
    @Test
    void embeddedModelFrameMapsBackToItsSingleInteractionAnchor() {
        var instance = WorldUiButtonComponents.WAREHOUSE_PAGE_PREVIOUS
            .instance("page_previous");
        var frame = instance.component().modelFrame();
        Vec3 right = new Vec3(-1.0D, 0.0D, 0.0D);
        Vec3 down = new Vec3(0.0D, -0.9238795325D, -0.3826834324D);
        Vec3 normal = new Vec3(0.0D, 0.3826834324D, -0.9238795325D);
        Vec3 modelCenter = frame.referenceCenterMcpx().scale(1.0D / 16.0D);
        var anchor = instance.place(BlockPos.ZERO, modelCenter,
            right, down, normal, Direction.NORTH);

        var basis = WorldUiButtonPlacementTransform.basis(anchor, frame);
        assertMapped(basis.transformDirection(vector(frame.localRight())), right);
        assertMapped(basis.transformDirection(vector(frame.localDown())), down);
        assertMapped(basis.transformDirection(vector(frame.localNormal())), normal);

        Vec3 interactionCenter = anchor.origin()
            .add(anchor.right().scale(anchor.worldWidth() * 0.5D))
            .add(anchor.down().scale(anchor.worldHeight() * 0.5D));
        Vec3 recovered = interactionCenter.subtract(anchor.normal().scale(
            frame.interactionOffsetMcpx() / 16.0D));
        assertVec(modelCenter, recovered);
    }

    private static Vector3f vector(Vec3 value) {
        return new Vector3f((float) value.x, (float) value.y, (float) value.z);
    }

    private static void assertMapped(Vector3f actual, Vec3 expected) {
        assertEquals(expected.x, actual.x, 1.0E-6D);
        assertEquals(expected.y, actual.y, 1.0E-6D);
        assertEquals(expected.z, actual.z, 1.0E-6D);
    }

    private static void assertVec(Vec3 expected, Vec3 actual) {
        assertEquals(expected.x, actual.x, 1.0E-8D);
        assertEquals(expected.y, actual.y, 1.0E-8D);
        assertEquals(expected.z, actual.z, 1.0E-8D);
    }
}
