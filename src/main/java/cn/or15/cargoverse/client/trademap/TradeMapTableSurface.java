package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.block.TradeMapTableStructure;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Local render plane shared by chart-table terrain and overlay layers. */
record TradeMapTableSurface(Vec3 origin, Vec3 right, Vec3 down, Vec3 front,
                            double drawableSize) {
    static final double LAYER_OFFSET = 0.002D;
    private static final double FRAME_INSET = 1.0D / 16.0D;

    static TradeMapTableSurface create(TradeMapTableStructure structure) {
        Vec3 front = direction(structure.facing());
        Vec3 right = direction(structure.right());
        Vec3 down = direction(structure.down());
        Vec3 blockCenter = new Vec3(0.5D, 0.5D, 0.5D);
        Vec3 topLeft = blockCenter
            .add(front.scale(5.0D / 16.0D + LAYER_OFFSET))
            .subtract(right.scale(0.5D))
            .subtract(down.scale(0.5D));
        double drawableSize = structure.size() - FRAME_INSET * 2.0D;
        Vec3 origin = topLeft.add(right.scale(FRAME_INSET))
            .add(down.scale(FRAME_INSET));
        return new TradeMapTableSurface(origin, right, down, front, drawableSize);
    }

    Vec3 point(double normalizedX, double normalizedY, double outward) {
        return this.origin.add(this.right.scale(normalizedX * this.drawableSize))
            .add(this.down.scale(normalizedY * this.drawableSize))
            .add(this.front.scale(outward));
    }

    void drawQuad(PoseStack poseStack, VertexConsumer consumer,
                  int light, int overlay, double x0, double y0,
                  double x1, double y1, double outward,
                  float u0, float v0, float u1, float v1) {
        Vec3 topLeft = point(x0, y0, outward);
        Vec3 bottomLeft = point(x0, y1, outward);
        Vec3 bottomRight = point(x1, y1, outward);
        Vec3 topRight = point(x1, y0, outward);
        PoseStack.Pose pose = poseStack.last();
        vertex(consumer, pose, topLeft, u0, v0, light, overlay);
        vertex(consumer, pose, bottomLeft, u0, v1, light, overlay);
        vertex(consumer, pose, bottomRight, u1, v1, light, overlay);
        vertex(consumer, pose, topRight, u1, v0, light, overlay);
    }

    Matrix4f textBasis() {
        return new Matrix4f()
            .m00((float) this.right.x).m01((float) this.right.y)
            .m02((float) this.right.z)
            .m10((float) this.down.x).m11((float) this.down.y)
            .m12((float) this.down.z)
            .m20((float) -this.front.x).m21((float) -this.front.y)
            .m22((float) -this.front.z);
    }

    private void vertex(VertexConsumer consumer, PoseStack.Pose pose,
                        Vec3 point, float u, float v, int light, int overlay) {
        consumer.addVertex(pose.pose(), (float) point.x, (float) point.y,
                (float) point.z)
            .setColor(255, 255, 255, 255)
            .setUv(u, v)
            .setOverlay(overlay)
            .setLight(light)
            .setNormal(pose, (float) this.front.x, (float) this.front.y,
                (float) this.front.z);
    }

    private static Vec3 direction(Direction direction) {
        return new Vec3(direction.getStepX(), direction.getStepY(),
            direction.getStepZ());
    }
}
