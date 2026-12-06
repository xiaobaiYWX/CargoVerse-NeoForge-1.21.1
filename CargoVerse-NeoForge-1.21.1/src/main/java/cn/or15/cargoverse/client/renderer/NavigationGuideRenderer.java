package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.NavigationGuideBlock;
import cn.or15.cargoverse.blockentity.NavigationGuideBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.effect.animation.NavigationOutputRotationPhases;
import cn.or15.cargoverse.client.gui.instrument.SplitFlapDisplay;
import cn.or15.cargoverse.client.worldui.WorldUiRenderContext;
import cn.or15.cargoverse.worldui.NavigationGuideDisplaySurface;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.client.gui.Font;
import net.minecraft.world.phys.Vec3;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.phys.AABB;

public final class NavigationGuideRenderer extends KineticBlockEntityRenderer<NavigationGuideBlockEntity> {
    private static final PartialModel ARROW = ModPartialModels.block("navigation_guide/arrow");
    private static final SplitFlapDisplay DESTINATION = new SplitFlapDisplay(21, SplitFlapDisplay.Alignment.CENTER);
    private final Map<NavigationGuideBlockEntity, DisplayState> displayStates = new WeakHashMap<>();
    private final Font font;

    public NavigationGuideRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
        font = context.getFont();
    }

    @Override protected void renderSafe(NavigationGuideBlockEntity guide, float partialTick,
        PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var state = guide.getBlockState();
        var consumer = buffers.getBuffer(RenderType.cutoutMipped());
        Direction facing = state.getValue(NavigationGuideBlock.HORIZONTAL_FACING);
        pose.pushPose();
        pose.translate(0.5D, 15.0D / 16.0D, 0.5D);
        // Authored arrow points north; positive steering errors are clockwise viewed from above.
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - facing.toYRot() - guide.renderedHeading(partialTick)));
        pose.translate(-0.5D, -15.0D / 16.0D, -0.5D);
        CachedBuffers.partial(ARROW, state).light(light).renderInto(pose, consumer);
        pose.popPose();

        // Keep Create's positional tooth offset, but preserve phase when output RPM changes.
        float cogDegrees = NavigationOutputRotationPhases.angleDegrees(
            guide, guide.outputSpeed(),
            getRotationOffsetForPosition(guide, guide.getBlockPos(), Direction.Axis.Y));
        var cog = CachedBuffers.partial(AllPartialModels.SHAFTLESS_COGWHEEL, state);
        kineticRotationTransform(cog, guide, Direction.Axis.Y,
            (float) Math.toRadians(cogDegrees), light);
        cog.renderInto(pose, consumer);

        // The vertical shaft belongs to the input stage, independently of the output cog.
        // End it inside the upper housing, rather than protruding through the arrow's pivot.
        pose.pushPose();
        pose.scale(1.0F, 10.0F / 16.0F, 1.0F);
        var shaft = CachedBuffers.partial(AllPartialModels.SHAFT, state);
        kineticRotationTransform(shaft, guide, Direction.Axis.Y,
            getAngleForBe(guide, guide.getBlockPos(), Direction.Axis.Y), light);
        shaft.renderInto(pose, consumer);
        pose.popPose();

        var display = displayStates.get(guide);
        var target = guide.destination();
        if (display == null || display.facing() != facing) {
            display = new DisplayState(facing, NavigationGuideDisplaySurface.create(guide.getBlockPos(), facing),
                Vec3.atLowerCornerOf(guide.getBlockPos()),
                display == null ? DESTINATION.createAnimationState() : display.animation(), target, coordinates(target));
            displayStates.put(guide, display);
        } else if (!Objects.equals(target, display.target())) {
            display = new DisplayState(facing, display.surface(), display.origin(), display.animation(),
                target, coordinates(target));
            displayStates.put(guide, display);
        }
        var displayContext = new WorldUiRenderContext(pose, buffers, font, display.surface(),
            display.origin(), light, overlay);
        DESTINATION.renderAnimated(displayContext, display.coordinates(),
            displayContext.canvasBounds(), 0.0005D, display.animation());
    }

    @Override public AABB getRenderBoundingBox(NavigationGuideBlockEntity guide) {
        return new AABB(guide.getBlockPos()).inflate(0.25D);
    }

    private static String coordinates(GlobalPos target) {
        return target == null ? "X--- Z---" : "X" + target.pos().getX() + " Z" + target.pos().getZ();
    }

    // Pure model-space values: retaining a display state cannot retain its weak entity key or level.
    private record DisplayState(Direction facing, SurfaceAnchor surface, Vec3 origin,
                                SplitFlapDisplay.AnimationState animation, GlobalPos target, String coordinates) {}
}
