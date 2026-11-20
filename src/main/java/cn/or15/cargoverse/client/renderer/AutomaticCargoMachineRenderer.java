package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.blockentity.AutomaticCargoMachineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class AutomaticCargoMachineRenderer implements BlockEntityRenderer<AutomaticCargoMachineBlockEntity> {
    private static final double RADIUS = 0.075;

    public AutomaticCargoMachineRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public void render(AutomaticCargoMachineBlockEntity machine, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        var origin = Vec3.atLowerCornerOf(machine.getBlockPos());
        if (machine.getLevel() != null) {
            TradeCargoDroneRenderer.renderAutomatic(machine.getBlockPos(), machine.facing(), machine.isLoading(), machine.flight(),
                machine.getLevel().getGameTime() + partial, machine.getBlockState(), pose, buffers, light);
        }

        float length = machine.beamLength();
        if (length <= 0) return;
        var forward = Vec3.atLowerCornerOf(machine.facing().getOpposite().getNormal());
        var start = machine.beamStart().subtract(origin);
        var end = start.add(forward.scale(length));
        var width = Vec3.atLowerCornerOf(machine.facing().getClockWise().getNormal()).scale(RADIUS);
        var height = new Vec3(0, RADIUS, 0);
        Vec3[] corners = {width.add(height), width.subtract(height), width.reverse().subtract(height), height.subtract(width)};
        var vertex = buffers.getBuffer(RenderType.debugQuads());
        for (int i = 0; i < corners.length; i++) {
            var a = corners[i];
            var b = corners[(i + 1) % corners.length];
            for (var point : new Vec3[]{start.add(a), end.add(a), end.add(b), start.add(b)}) {
                vertex.addVertex(pose.last().pose(), (float)point.x, (float)point.y, (float)point.z)
                    .setColor(82, 203, 255, 58);
            }
        }
    }

    @Override public AABB getRenderBoundingBox(AutomaticCargoMachineBlockEntity machine) {
        var start = machine.beamStart();
        var end = start.add(Vec3.atLowerCornerOf(machine.facing().getOpposite().getNormal()).scale(machine.beamLength()));
        long tick = machine.getLevel() == null ? 0 : machine.getLevel().getGameTime();
        return TradeCargoDroneRenderer.bounds(machine.getBlockPos(), machine.flight(), tick, 1)
            .minmax(new AABB(start, end).inflate(RADIUS));
    }
}
