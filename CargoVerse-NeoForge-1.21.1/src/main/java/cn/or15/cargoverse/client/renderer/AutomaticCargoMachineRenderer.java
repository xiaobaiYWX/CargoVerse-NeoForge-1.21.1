package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.blockentity.AutomaticCargoMachineBlockEntity;
import cn.or15.cargoverse.client.ponder.AutomaticCargoPonderPlayback;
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
        var level = machine.getLevel();
        if (level == null) return;
        var playback = AutomaticCargoPonderPlayback.get(level);
        var flight = playback == null ? machine.flight() : playback.flight();
        double time = playback == null ? DroneRenderTime.atFrame(level.getGameTime(), partial) : playback.time(partial);
        TradeCargoDroneRenderer.renderAutomatic(machine.getBlockPos(), machine.facing(), machine.isLoading(), flight,
            time, machine.getBlockState(), pose, buffers, light);

        float length = playback == null ? machine.beamLength() : playback.beamLength();
        if (length <= 0) return;
        var forward = Vec3.atLowerCornerOf(machine.facing().getOpposite().getNormal());
        var start = machine.beamStart().subtract(Vec3.atLowerCornerOf(machine.getBlockPos()));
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
        var level = machine.getLevel();
        var playback = AutomaticCargoPonderPlayback.get(level);
        var flight = playback == null ? machine.flight() : playback.flight();
        double time = playback == null ? (level == null ? 0 : level.getGameTime()) : playback.time(0);
        float beamLength = playback == null ? machine.beamLength() : playback.beamLength();
        var start = machine.beamStart();
        var end = start.add(Vec3.atLowerCornerOf(machine.facing().getOpposite().getNormal()).scale(beamLength));
        return TradeCargoDroneRenderer.bounds(machine.getBlockPos(), flight, time, 1)
            .minmax(new AABB(start, end).inflate(RADIUS));
    }
}
