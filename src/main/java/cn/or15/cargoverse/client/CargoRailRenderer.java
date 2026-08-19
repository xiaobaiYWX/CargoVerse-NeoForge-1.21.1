package cn.or15.cargoverse.client;

import cn.or15.cargoverse.blockentity.CargoRailBlockEntity;
import cn.or15.cargoverse.blockentity.CargoRailPathSavedData;
import cn.or15.cargoverse.rail.CargoRailPlacementPath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import cn.or15.cargoverse.block.CargoRailBlock;
import cn.or15.cargoverse.block.CargoRailInterfaceBlock;
import cn.or15.cargoverse.registry.ModItems;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Renders the exact three-dimensional line-arc-line geometry used by rail physics. */
public final class CargoRailRenderer implements BlockEntityRenderer<CargoRailBlockEntity> {
    private static final double HALF_WIDTH = 0.045D;
    /** Create samples approximately twice per block and stretches each narrow rail piece between samples. */
    private static final double SEGMENTS_PER_BLOCK = 2.0D;
    /** Curves use fewer, longer chords; overlap below hides the remaining chord gaps. */
    private static final double CURVE_SEGMENTS_PER_BLOCK = 1.5D;
    /** Half of the 29.5 px distance between the centres of the supplied left/right models. */
    private static final double HALF_TRACK_GAUGE = 14.75D / 16.0D;
    private static final double LEFT_MODEL_CENTER_X = -HALF_TRACK_GAUGE;
    private static final double RIGHT_MODEL_CENTER_X = HALF_TRACK_GAUGE;
    private static final int STRAIGHT_CONNECTOR_INTERVAL_SEGMENTS = 8;
    /** Geometry is immutable after path creation; mirror Create and bake it once instead of sampling every frame. */
    private static final Map<CargoRailBlockEntity, Map<UUID, CachedTrack>> BAKED_TRACKS = new WeakHashMap<>();
    private static final ItemStack TRACK_MODEL = new ItemStack(ModItems.CARGO_RAIL.get());
    private static final ItemStack INTERFACE_MODEL = new ItemStack(ModItems.CARGO_RAIL_INTERFACE.get());
    public CargoRailRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public void render(CargoRailBlockEntity rail, float partialTick, PoseStack poseStack,
                                 MultiBufferSource buffers, int packedLight, int packedOverlay) {
        renderNode(rail, poseStack, buffers, packedLight, packedOverlay);
        if (!rail.hasPath()) return;
        BlockPos origin = rail.getBlockPos();
        List<CargoRailPathSavedData.Path> owned = rail.paths().stream()
            .filter(path -> origin.equals(path.startNode()))
            .toList();
        Map<UUID, CachedTrack> cache = BAKED_TRACKS.computeIfAbsent(rail, ignored -> new java.util.HashMap<>());
        cache.keySet().retainAll(owned.stream().map(CargoRailPathSavedData.Path::id).collect(java.util.stream.Collectors.toSet()));
        for (CargoRailPathSavedData.Path path : owned) {
            // A path may be authored by clicking either endpoint first. Rendering must not
            // inherit that transient order, otherwise the same wall turn gets a different
            // handed frame when its vertical node happens to be the saved end node.
            boolean reverse = Long.compareUnsigned(path.startNode().asLong(), path.endNode().asLong()) > 0;
            Vec3 start = relative(reverse ? path.endPoint() : path.startPoint(), origin);
            Vec3 entry = relative(reverse ? path.exit() : path.entry(), origin);
            Vec3 exit = relative(reverse ? path.entry() : path.exit(), origin);
            Vec3 end = relative(reverse ? path.startPoint() : path.endPoint(), origin);
            Vec3 center = relative(path.center(), origin);
            Vec3 radialStart = entry.subtract(center), radialEnd = exit.subtract(center);
            CargoRailPlacementPath.Arc arc = radialStart.lengthSqr() < 1.0E-8D || radialEnd.lengthSqr() < 1.0E-8D
                ? null : new CargoRailPlacementPath.Arc(center, entry, exit);
            renderTrackModel(rail, path.id(), cache, poseStack, buffers, packedLight, packedOverlay,
                start, end, arc,
                reverse ? path.endFace() : path.startFace(),
                reverse ? path.startFace() : path.endFace());
        }
    }
    public static void renderPath(PoseStack poseStack, VertexConsumer fill, Vec3 start, Vec3 end,
                                  CargoRailPlacementPath.Arc arc,
                                  float red, float green, float blue, float alpha) {
        if (arc == null) {
            renderLine(poseStack, fill, start, end, red, green, blue, alpha);
            return;
        }
        Vec3 center = arc.center(), entry = arc.entry(), exit = arc.exit();
        Vec3 radialStart = entry.subtract(center), radialEnd = exit.subtract(center);
        renderLine(poseStack, fill, start, entry, red, green, blue, alpha);
        Vec3 previous = entry;
        int curveSegments = curveSegmentCount(radialStart.length());
        for (int i=1;i<=curveSegments;i++) {
            double a = Math.PI * 0.5D * i / curveSegments;
            Vec3 current = center.add(radialStart.scale(Math.cos(a))).add(radialEnd.scale(Math.sin(a)));
            renderLine(poseStack, fill, previous, current, red, green, blue, alpha); previous = current;
        }
        renderLine(poseStack, fill, exit, end, red, green, blue, alpha);
    }
    @Override public boolean shouldRenderOffScreen(CargoRailBlockEntity rail) { return rail.hasPath(); }
    @Override public AABB getRenderBoundingBox(CargoRailBlockEntity rail) {
        if (!rail.hasPath()) return new AABB(rail.getBlockPos()).inflate(2.0D);
        AABB bounds = new AABB(rail.getBlockPos()).inflate(2.0D);
        for (CargoRailPathSavedData.Path path : rail.paths()) {
            if (!rail.getBlockPos().equals(path.startNode())) continue;
            bounds = bounds.minmax(new AABB(path.startPoint(), path.endPoint()))
                .minmax(new AABB(path.entry(), path.exit()));
        }
        return bounds.inflate(2.0D);
    }
    @Override public int getViewDistance() { return 192; }

    private static void renderNode(CargoRailBlockEntity rail, PoseStack poseStack,
                                   MultiBufferSource buffers, int light, int overlay) {
        var state = rail.getBlockState();
        if (state.getBlock() instanceof CargoRailInterfaceBlock) {
            renderOrientedModel(state.getValue(CargoRailInterfaceBlock.AXIS),
                state.getValue(CargoRailInterfaceBlock.FACING),
                Minecraft.getInstance().getModelManager().getModel(CargoVerseClient.CARGO_RAIL_INTERFACE),
                INTERFACE_MODEL, poseStack, buffers, light, overlay);
            return;
        }
        if (!(state.getBlock() instanceof CargoRailBlock)) return;
        Direction.Axis axis = state.getValue(CargoRailBlock.AXIS);
        Direction face = state.getValue(CargoRailBlock.FACING);
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(
            state.getValue(CargoRailBlock.POWERED)
                ? CargoVerseClient.CARGO_RAIL_NODE_ON : CargoVerseClient.CARGO_RAIL_NODE_OFF);
        renderOrientedModel(axis, face, model, TRACK_MODEL, poseStack, buffers, light, overlay);
    }

    private static void renderOrientedModel(Direction.Axis axis, Direction face,
                                            BakedModel model, ItemStack stack,
                                            PoseStack poseStack, MultiBufferSource buffers,
                                            int light, int overlay) {
        Vec3 tangent = axisVector(axis);
        Vec3 normal = direction(face);
        if (Math.abs(normal.dot(tangent)) > 0.5D) return;
        Vec3 side = normal.cross(tangent).normalize();
        Matrix3f basis = new Matrix3f();
        basis.setColumn(0, (float) side.x, (float) side.y, (float) side.z);
        basis.setColumn(1, (float) normal.x, (float) normal.y, (float) normal.z);
        basis.setColumn(2, (float) tangent.x, (float) tangent.y, (float) tangent.z);
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.mulPose(new Quaternionf().setFromNormalized(basis));
        Minecraft.getInstance().getItemRenderer().render(
            stack, ItemDisplayContext.NONE, false, poseStack, buffers, light, overlay, model);
        poseStack.popPose();
    }

    private static void renderTrackModel(CargoRailBlockEntity rail, UUID pathId,
                                         Map<UUID, CachedTrack> cache, PoseStack poseStack,
                                         MultiBufferSource buffers, int light, int overlay,
                                         Vec3 start, Vec3 end, CargoRailPlacementPath.Arc arc,
                                         Direction startFace, Direction endFace) {
        Vec3 startNormal = direction(startFace);
        Vec3 endNormal = direction(endFace);
        CachedTrack cached = cache.get(pathId);
        if (cached == null) {
            cached = new CachedTrack(pathId,
                bakeSegments(start, end, arc, startNormal, endNormal));
            cache.put(pathId, cached);
        }
        // Track sides inherit the start node's authored local frame. Do not infer
        // left/right again from world direction or swap the exported half-models.
        BakedModel leftModel = Minecraft.getInstance().getModelManager().getModel(CargoVerseClient.CARGO_RAIL_TRACK_LEFT);
        BakedModel rightModel = Minecraft.getInstance().getModelManager().getModel(CargoVerseClient.CARGO_RAIL_TRACK_RIGHT);
        BakedModel substructure = Minecraft.getInstance().getModelManager().getModel(CargoVerseClient.CARGO_RAIL_TRACK_SUBSTRUCTURE);
        for (BakedSegment segment : cached.segments) {
            Vec3 leftFrom = segment.leftFrom;
            Vec3 leftTo = segment.leftTo;
            Vec3 rightFrom = segment.rightFrom;
            Vec3 rightTo = segment.rightTo;
            if (segment.curved) {
                // Both rails are assembled from straight model chords. Extend
                // every curved chord on both sides so neither the shorter
                // inner arc nor a cross-plane pair exposes fan-shaped gaps.
                // Authored node endpoints remain exact.
                if (!segment.touchesStartNode) {
                    leftFrom = extendStart(leftFrom, leftTo);
                    rightFrom = extendStart(rightFrom, rightTo);
                }
                if (!segment.touchesEndNode) {
                    leftTo = extendEnd(segment.leftFrom, segment.leftTo);
                    rightTo = extendEnd(segment.rightFrom, segment.rightTo);
                }
            }
            renderModelSegment(rail, poseStack, buffers, light, overlay,
                leftFrom, leftTo, segment.normal, segment.side, rightModel, RIGHT_MODEL_CENTER_X,
                segment.curved && segment.outerInset ? 0.997F : 1.0F);
            renderModelSegment(rail, poseStack, buffers, light, overlay,
                rightFrom, rightTo, segment.normal, segment.side, leftModel, LEFT_MODEL_CENTER_X,
                segment.curved && segment.outerInset ? 0.997F : 1.0F);
            if (!segment.curved && segment.connector) {
                renderAccessory(poseStack, buffers, light, overlay,
                    segment.centerFrom, segment.centerTo, segment.normal, segment.side, substructure);
            }
        }
    }

    private static Vec3 extendStart(Vec3 from, Vec3 to) {
        return from.add(from.subtract(to).scale(0.10D));
    }

    private static Vec3 extendEnd(Vec3 from, Vec3 to) {
        return to.add(to.subtract(from).scale(0.10D));
    }

    private static void renderAccessory(PoseStack poseStack, MultiBufferSource buffers, int light, int overlay,
                                        Vec3 from, Vec3 to, Vec3 normal, Vec3 desiredSide,
                                        BakedModel model) {
        Vec3 tangent = to.subtract(from);
        if (tangent.lengthSqr() < 1.0E-8D) return;
        tangent = tangent.normalize();
        Vec3 side = normal.cross(tangent).normalize();
        if (side.dot(desiredSide) < 0.0D) {
            tangent = tangent.scale(-1.0D);
            side = side.scale(-1.0D);
        }
        Matrix3f basis = new Matrix3f();
        basis.setColumn(0, (float) side.x, (float) side.y, (float) side.z);
        basis.setColumn(1, (float) normal.x, (float) normal.y, (float) normal.z);
        basis.setColumn(2, (float) tangent.x, (float) tangent.y, (float) tangent.z);
        Vec3 midpoint = from.add(to).scale(0.5D).subtract(normal.scale(0.5D));
        poseStack.pushPose();
        poseStack.translate(midpoint.x, midpoint.y, midpoint.z);
        poseStack.mulPose(new Quaternionf().setFromNormalized(basis));
        Minecraft.getInstance().getItemRenderer().render(
            TRACK_MODEL, ItemDisplayContext.NONE, false, poseStack, buffers, light, overlay, model);
        poseStack.popPose();
    }

    private static void renderModelSegment(CargoRailBlockEntity rail, PoseStack poseStack,
                                           MultiBufferSource buffers, int light, int overlay,
                                           Vec3 from, Vec3 to, Vec3 normal, Vec3 desiredSide,
                                           BakedModel model, double localCenterX) {
        renderModelSegment(rail, poseStack, buffers, light, overlay,
            from, to, normal, desiredSide, model, localCenterX, 1.0F);
    }

    private static void renderModelSegment(CargoRailBlockEntity rail, PoseStack poseStack,
                                           MultiBufferSource buffers, int light, int overlay,
                                           Vec3 from, Vec3 to, Vec3 normal, Vec3 desiredSide,
                                           BakedModel model, double localCenterX,
                                           float crossSectionScale) {
        Vec3 chord = to.subtract(from);
        double length = chord.length();
        if (length < 1.0E-6D) return;
        Vec3 tangent = chord.scale(1.0D / length);
        normal = normal.normalize();
        Vec3 cross = normal.cross(tangent).normalize();
        Matrix3f basis = new Matrix3f();
        basis.setColumn(0, (float) cross.x, (float) cross.y, (float) cross.z);
        basis.setColumn(1, (float) normal.x, (float) normal.y, (float) normal.z);
        basis.setColumn(2, (float) tangent.x, (float) tangent.y, (float) tangent.z);

        poseStack.pushPose();
        // ItemRenderer already centres a block model around the local origin.
        // Place that origin at the segment midpoint; the additional half-block
        // normal offset converts the physics surface path back to model space.
        Vec3 midpoint = from.add(to).scale(0.5D).subtract(normal.scale(0.5D));
        poseStack.translate(midpoint.x, midpoint.y, midpoint.z);
        poseStack.mulPose(new Quaternionf().setFromNormalized(basis));
        poseStack.scale(crossSectionScale, crossSectionScale, (float) length);
        // Each partial model keeps the shared Blockbench coordinate system.
        // Cancel its baked lateral offset after selecting the actual left/right
        // path so it is not applied twice.
        poseStack.translate((float) -localCenterX, 0.0F, 0.0F);
        Minecraft.getInstance().getItemRenderer().render(
            TRACK_MODEL, ItemDisplayContext.NONE, false, poseStack, buffers, light, overlay, model);
        poseStack.popPose();
    }

    private static List<TrackSample> buildSamples(Vec3 start, Vec3 end,
                                                   CargoRailPlacementPath.Arc arc,
                                                   Vec3 startNormal, Vec3 endNormal) {
        List<TrackSample> result = new ArrayList<>();
        if (arc == null) {
            appendLine(result, start, end, startNormal, endNormal, true);
            return result;
        }
        Vec3 center = arc.center();
        Vec3 radialStart = arc.entry().subtract(center);
        Vec3 radialEnd = arc.exit().subtract(center);
        if (start.distanceToSqr(arc.entry()) < 1.0E-8D) {
            // A minimum-radius turn can begin directly at the node.  There is
            // then no straight lead from which appendLine can derive a tangent.
            // The old generic +Z fallback made exactly one quadrant correct and
            // gave every other axis/sign the wrong first side vector.  For the
            // quarter-circle parameterisation below, dP/dAngle at angle zero is
            // radialEnd, so use that exact entry tangent instead.
            result.add(sample(arc.entry(), radialEnd.normalize(), startNormal));
        } else {
            appendLine(result, start, arc.entry(), startNormal, startNormal, true);
        }
        int curveSegments = curveSegmentCount(radialStart.length());
        for (int i = 1; i <= curveSegments; i++) {
            double angle = Math.PI * 0.5D * i / curveSegments;
            Vec3 position = center.add(radialStart.scale(Math.cos(angle))).add(radialEnd.scale(Math.sin(angle)));
            Vec3 tangent = radialStart.scale(-Math.sin(angle)).add(radialEnd.scale(Math.cos(angle))).normalize();
            result.add(sample(position, tangent,
                interpolateNormal(startNormal, endNormal, i / (double) curveSegments, tangent)));
        }
        appendLine(result, arc.exit(), end, endNormal, endNormal, false);
        return result;
    }

    private static List<BakedSegment> bakeSegments(Vec3 start, Vec3 end,
                                                   CargoRailPlacementPath.Arc arc,
                                                   Vec3 startNormal, Vec3 endNormal) {
        List<TrackSample> samples = buildSamples(start, end, arc, startNormal, endNormal);
        List<BakedSegment> result = new ArrayList<>(Math.max(0, samples.size() - 1));
        int straightSegments = 0;
        int curvedSegments = 0;
        Vec3 curveCenter = arc == null ? null : arc.center();
        double curveRadius = arc == null ? 0.0D : arc.entry().distanceTo(arc.center());
        boolean crossPlane = startNormal.dot(endNormal) < 0.999D;
        for (int i = 1; i < samples.size(); i++) {
            TrackSample previous = samples.get(i - 1);
            TrackSample current = samples.get(i);
            Vec3 centerMidpoint = previous.position.add(current.position).scale(0.5D);
            boolean curved = curveCenter != null
                && Math.abs(centerMidpoint.distanceTo(curveCenter) - curveRadius) < 0.2D;
            if (curved) straightSegments = 0;
            else straightSegments++;
            Vec3 leftFrom = previous.position.add(previous.side.scale(HALF_TRACK_GAUGE));
            Vec3 leftTo = current.position.add(current.side.scale(HALF_TRACK_GAUGE));
            Vec3 rightFrom = previous.position.subtract(previous.side.scale(HALF_TRACK_GAUGE));
            Vec3 rightTo = current.position.subtract(current.side.scale(HALF_TRACK_GAUGE));
            boolean outerLeft = curved && leftFrom.add(leftTo).scale(0.5D).distanceToSqr(curveCenter)
                > rightFrom.add(rightTo).scale(0.5D).distanceToSqr(curveCenter);
            boolean outerInset = curved && (curvedSegments++ & 1) == 1;
            // A pure quarter-turn can begin or end directly at a node, without a
            // straight lead.  The outer-rail overlap used between internal arc
            // chords must never extend beyond either authored path endpoint or
            // it cuts across the node.  Position-based flags make this rule
            // independent of world axis, wall face and path traversal order.
            boolean touchesStartNode = curved
                && previous.position.distanceToSqr(start) < 1.0E-8D;
            boolean touchesEndNode = curved
                && current.position.distanceToSqr(end) < 1.0E-8D;
            Vec3 segmentSide = previous.side.add(current.side);
            segmentSide = segmentSide.lengthSqr() < 1.0E-8D
                ? previous.side
                : segmentSide.normalize();
            result.add(new BakedSegment(
                previous.position, current.position,
                leftFrom, leftTo, rightFrom, rightTo,
                previous.normal.add(current.normal).normalize(), segmentSide, curved, outerLeft,
                crossPlane, outerInset, touchesStartNode, touchesEndNode,
                !curved && straightSegments % STRAIGHT_CONNECTOR_INTERVAL_SEGMENTS == 4));
        }
        return List.copyOf(result);
    }

    private static void appendLine(List<TrackSample> result, Vec3 from, Vec3 to,
                                   Vec3 fromNormal, Vec3 toNormal, boolean includeStart) {
        Vec3 delta = to.subtract(from);
        double length = delta.length();
        if (length < 1.0E-6D) {
            if (includeStart && result.isEmpty()) result.add(sample(from, new Vec3(0, 0, 1), fromNormal));
            return;
        }
        Vec3 tangent = delta.scale(1.0D / length);
        int segments = Math.max(1, (int) Math.ceil(length * SEGMENTS_PER_BLOCK));
        int first = includeStart ? 0 : 1;
        for (int i = first; i <= segments; i++) {
            double progress = i / (double) segments;
            result.add(sample(from.lerp(to, progress), tangent,
                interpolateNormal(fromNormal, toNormal, progress, tangent)));
        }
    }

    private static TrackSample sample(Vec3 position, Vec3 tangent, Vec3 normal) {
        Vec3 side = normal.cross(tangent).normalize();
        return new TrackSample(position, tangent, side, normal);
    }

    private static int curveSegmentCount(double radius) {
        return Math.max(2, (int) Math.ceil(Math.PI * 0.5D * radius * CURVE_SEGMENTS_PER_BLOCK));
    }

    private static Vec3 interpolateNormal(Vec3 from, Vec3 to, double progress, Vec3 tangent) {
        Vec3 normal = from.scale(1.0D - progress).add(to.scale(progress));
        normal = normal.subtract(tangent.scale(normal.dot(tangent)));
        return normal.lengthSqr() < 1.0E-8D ? from : normal.normalize();
    }

    private static Vec3 direction(Direction direction) {
        return new Vec3(direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }

    private static Vec3 axisVector(Direction.Axis axis) {
        return switch (axis) {
            case X -> new Vec3(1, 0, 0);
            case Y -> new Vec3(0, 1, 0);
            case Z -> new Vec3(0, 0, 1);
        };
    }

    private record TrackSample(Vec3 position, Vec3 tangent, Vec3 side, Vec3 normal) {}
    private record BakedSegment(Vec3 centerFrom, Vec3 centerTo,
                                Vec3 leftFrom, Vec3 leftTo, Vec3 rightFrom, Vec3 rightTo,
                                Vec3 normal, Vec3 side, boolean curved, boolean outerLeft,
                                boolean crossPlane, boolean outerInset,
                                boolean touchesStartNode, boolean touchesEndNode,
                                boolean connector) {}
    private record CachedTrack(UUID pathId, List<BakedSegment> segments) {}
    public static void renderLine(PoseStack poseStack, VertexConsumer fill, Vec3 from, Vec3 to,
                                  float red, float green, float blue, float alpha) {
        Vec3 delta = to.subtract(from);
        double length = delta.length();
        if (length < 1.0E-8D) return;
        Vec3 direction = delta.scale(1.0D / length);
        Vec3 midpoint = from.add(to).scale(0.5D);
        poseStack.pushPose();
        poseStack.translate(midpoint.x, midpoint.y, midpoint.z);
        poseStack.mulPose(new Quaternionf().rotationTo(1.0F, 0.0F, 0.0F,
            (float) direction.x, (float) direction.y, (float) direction.z));
        double halfLength = length * 0.5D + HALF_WIDTH * 0.2D;
        LevelRenderer.addChainedFilledBoxVertices(poseStack, fill,
            -halfLength, -HALF_WIDTH, -HALF_WIDTH,
            halfLength, HALF_WIDTH, HALF_WIDTH,
            red, green, blue, alpha);
        poseStack.popPose();
    }
    private static Vec3 relative(Vec3 point, BlockPos origin) { return point.subtract(origin.getX(),origin.getY(),origin.getZ()); }
}
