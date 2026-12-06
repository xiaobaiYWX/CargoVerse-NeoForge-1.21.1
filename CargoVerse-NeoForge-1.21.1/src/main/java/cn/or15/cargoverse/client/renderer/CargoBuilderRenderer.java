package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.block.CargoBuilderBlock;
import cn.or15.cargoverse.blockentity.CargoBuilderBlockEntity;
import cn.or15.cargoverse.client.effect.animation.ModPartialModels;
import cn.or15.cargoverse.client.gui.instrument.*;
import cn.or15.cargoverse.client.ponder.CargoBuilderPonderPlayback;
import cn.or15.cargoverse.client.preview.CargoPreviewMeshes;
import cn.or15.cargoverse.client.worldui.*;
import cn.or15.cargoverse.client.worldui.button.WorldUiLargeButtonComponentRenderer;
import cn.or15.cargoverse.client.worldui.terminal.CargoBuilderViewState;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.terminal.CargoBuilderWorldUi;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;

import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.*;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/** Construction is a visual workpiece; only the final transaction places functional blocks. */
public final class CargoBuilderRenderer implements BlockEntityRenderer<CargoBuilderBlockEntity> {
    private static final PartialModel BLANK = ModPartialModels.block("cargo_builder/blank");
    private static final PartialModel PRINTED = ModPartialModels.block("cargo_builder/printed");
    private static final PartialModel BODY = ModPartialModels.block("cargo_builder/body");
    private static final SplitFlapDisplay NAME =
            new SplitFlapDisplay(
                    20,
                    SplitFlapDisplay.Alignment.LEFT,
                    InstrumentInfo.localized("builder_blueprint"));
    private static final InstrumentStateCache<SplitFlapDisplay.AnimationState> NAME_ANIMATIONS =
            new InstrumentStateCache<>(ignored -> NAME.createAnimationState());
    private static final StatusLight PRINTING =
            new StatusLight(InstrumentInfo.localized("builder_printing"));
    private static final StatusLight MATERIALS =
            new StatusLight(InstrumentInfo.localized("builder_materials"));
    private static final StatusLight OBSTRUCTION =
            new StatusLight(InstrumentInfo.localized("builder_obstruction"));
    private final Font font;
    private static final CargoBuilderDrones DRONES = new CargoBuilderDrones();
    private final Map<CargoBuilderBlockEntity, Parts> cached = new WeakHashMap<>();

    private record Parts(
            CargoStructurePreviewSnapshot source,
            int layer,
            CargoStructurePreviewSnapshot built,
            CargoStructurePreviewSnapshot pending) {}

    public CargoBuilderRenderer(BlockEntityRendererProvider.Context c) {
        font = c.getFont();
    }

    @Override
    public void render(
            CargoBuilderBlockEntity be,
            float partial,
            PoseStack poses,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        var ponder = CargoBuilderPonderPlayback.get(be.getLevel());
        renderTerminal(be, partial, poses, buffers, light, overlay, ponder);
        DRONES.render(be, partial, poses, buffers, ponder);
        var source = be.preview;
        if (source.isEmpty()) return;
        int layer = ponder != null ? ponder.builtLayers(source.sizeY(), partial)
                : be.duration <= 0 ? 0 : (int) ((long) source.sizeY() * be.progress / be.duration);
        var parts = cached.get(be);
        if (parts == null || parts.source() != source || parts.layer() != layer) {
            var done = source.blocks().stream().filter(b -> b.y() < layer).toList();
            var todo = source.blocks().stream().filter(b -> b.y() >= layer).toList();
            parts =
                    new Parts(
                            source,
                            layer,
                            new CargoStructurePreviewSnapshot(
                                    source.sizeX(), source.sizeY(), source.sizeZ(), 0, done),
                            new CargoStructurePreviewSnapshot(
                                    source.sizeX(), source.sizeY(), source.sizeZ(), 0, todo));
            cached.put(be, parts);
        }
        poses.pushPose();
        var delta = be.outputOrigin.subtract(be.getBlockPos());
        poses.translate(delta.getX(), delta.getY(), delta.getZ());
        CargoPreviewMeshes.render(parts.built(), poses, buffers, LightTexture.FULL_BRIGHT, overlay);
        CargoPreviewMeshes.render(
                parts.pending(),
                poses,
                buffers,
                LightTexture.FULL_BRIGHT,
                overlay,
                0x6655DDEE,
                true);
        poses.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(CargoBuilderBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public AABB getRenderBoundingBox(CargoBuilderBlockEntity be) {
        AABB body = DRONES.bounds(be);
        return be.preview.isEmpty()
                ? body
                : body.minmax(
                        new AABB(
                                Vec3.atLowerCornerOf(be.outputOrigin),
                                Vec3.atLowerCornerOf(
                                        be.outputOrigin.offset(
                                                be.preview.sizeX(),
                                                be.preview.sizeY(),
                                                be.preview.sizeZ()))));
    }

    public static void tickDroneEffects(Minecraft minecraft) {
        DRONES.tickEffects(minecraft);
    }

    private void renderTerminal(
            CargoBuilderBlockEntity be,
            float partial,
            PoseStack poses,
            MultiBufferSource buffers,
            int light,
            int overlay,
            @Nullable CargoBuilderPonderPlayback ponder) {
        var state = be.getBlockState();
        Direction facing = state.getValue(CargoBuilderBlock.FACING);
        if (be.getLevel() != null)
            light = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().above(2));
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(
                Axis.YP.rotationDegrees(
                        switch (facing) {
                            case EAST -> 270;
                            case SOUTH -> 180;
                            case WEST -> 90;
                            default -> 0;
                        }));
        poses.translate(-0.5, 0, -0.5);
        CachedBuffers.partial(BODY, state)
                .light(light)
                .renderInto(poses, buffers.getBuffer(RenderType.cutout()));
        var blueprint=be.displayedBlueprint();
        if (!blueprint.isEmpty()) CachedBuffers.partial(
            cn.or15.cargoverse.manufacturing.builder.CargoBlueprints.isBlank(blueprint) ? BLANK : PRINTED,state)
            .light(light).renderInto(poses,buffers.getBuffer(RenderType.cutout()));
        poses.popPose();
        var target = be.worldUiTargetSnapshot();
        Vec3 origin = Vec3.atLowerCornerOf(be.getBlockPos());
        if (be.getLevel() instanceof ClientLevel level) {
            for (var button : List.of(CargoBuilderWorldUi.START, CargoBuilderWorldUi.OPEN))
                WorldUiLargeButtonComponentRenderer.renderPlaced(
                        button,
                        target.requireSurface(button.buttonId()),
                        origin,
                        level,
                        CargoBuilderWorldUi.ID,
                        be.getBlockPos(),
                        state,
                        poses,
                        buffers,
                        font,
                        light);
        } else if (ponder != null) {
            for (var button : List.of(CargoBuilderWorldUi.START, CargoBuilderWorldUi.OPEN))
                WorldUiLargeButtonComponentRenderer.renderPlaced(
                        button, target.requireSurface(button.buttonId()), origin,
                        ponder.buttonProgress(button, partial), state, poses, buffers, font, light);
        }
        WorldUiWorldRenderer.render(
                target,
                new CargoBuilderViewState(
                        target.revision(),
                        be.name,
                        be.printing(),
                        be.missingMaterials(),
                        be.areaObstructed(),
                        be.getBlockPos().asLong()),
                partial,
                poses,
                buffers,
                font,
                origin,
                light,
                overlay);
    }

    public static void registerWorldUiRenderer() {
        CargoBuilderDrones.init();
        WorldUiRendererRegistry.GLOBAL.register(
                CargoBuilderWorldUi.ID,
                CargoBuilderViewState.class,
                CargoBuilderRenderer::renderCanvas);
    }

    private static void renderCanvas(WorldUiRenderContext context, CargoBuilderViewState state) {
        switch (context.surfaceId()) {
            case CargoBuilderWorldUi.NAME ->
                    NAME.renderAnimated(
                            context,
                            state.name().isBlank() ? "---" : state.name(),
                            new SurfaceRect(0, 0, 112, 16),
                            0.0002,
                            NAME_ANIMATIONS.stateFor(state.animationKey()));
            case CargoBuilderWorldUi.PRINTING ->
                    PRINTING.render(
                            context,
                            Component.translatable("display.cargoverse.builder.printing"),
                            state.printing() ? StatusLight.State.GREEN : StatusLight.State.OFF,
                            new SurfaceRect(0, 0, 40, 8),
                            0.0002);
            case CargoBuilderWorldUi.MATERIALS ->
                    MATERIALS.render(
                            context,
                            Component.translatable("display.cargoverse.builder.materials"),
                            state.missingMaterials()
                                    ? StatusLight.State.YELLOW
                                    : StatusLight.State.OFF,
                            new SurfaceRect(0, 0, 40, 8),
                            0.0002);
            case CargoBuilderWorldUi.OBSTRUCTION ->
                    OBSTRUCTION.render(
                            context,
                            Component.translatable("display.cargoverse.builder.obstruction"),
                            state.obstructed() ? StatusLight.State.RED : StatusLight.State.OFF,
                            new SurfaceRect(0, 0, 40, 8),
                            0.0002);
        }
    }
}
