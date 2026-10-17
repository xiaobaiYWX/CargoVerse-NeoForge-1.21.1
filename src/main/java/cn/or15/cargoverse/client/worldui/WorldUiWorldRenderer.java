package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.WorldUiResolvedHit;
import cn.or15.cargoverse.worldui.action.WorldUiInteractionService;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;
import java.util.Optional;

/** Shared entry point used by block-entity renderers without opening a Screen. */
public final class WorldUiWorldRenderer {
    /** Standard gameplay entry point using the global registries. */
    public static void render(WorldUiTargetSnapshot target,
                              WorldUiViewState state,
                              float partialTick,
                              PoseStack poseStack,
                              MultiBufferSource buffers,
                              Font font,
                              Vec3 renderOrigin,
                              int packedLight,
                              int packedOverlay) {
        render(WorldUiDefinitionRegistry.GLOBAL, WorldUiRendererRegistry.GLOBAL,
            target, state, partialTick, poseStack, buffers, font, renderOrigin,
            packedLight, packedOverlay);
    }

    /** Injectable overload retained for isolated tests and custom registries. */
    public static void render(WorldUiDefinitionRegistry definitions,
                              WorldUiRendererRegistry renderers,
                              WorldUiTargetSnapshot target,
                              WorldUiViewState state,
                              float partialTick,
                              PoseStack poseStack,
                              MultiBufferSource buffers,
                              Font font,
                              Vec3 renderOrigin,
                              int packedLight,
                              int packedOverlay) {
        Objects.requireNonNull(definitions, "definitions");
        Objects.requireNonNull(renderers, "renderers");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(state, "state");
        if (state.revision() != target.revision()) return;
        Optional<WorldUiDefinition> definitionResult = definitions.get(target.definitionId());
        if (definitionResult.isEmpty()) return;
        WorldUiDefinition definition = definitionResult.get();
        Optional<WorldUiResolvedHit> hovered = WorldUiHoverResolver.resolveRay(
            definitions, target,
            Math.sqrt(WorldUiInteractionService.DEFAULT_MAX_REACH_SQUARED)
                + WorldUiInteractionService.DEFAULT_PLANE_TOLERANCE);
        for (SurfaceAnchor anchor : target.surfaces()) {
            Optional<WorldUiSurfaceDefinition> surfaceResult = definition.surface(anchor.surfaceId());
            if (surfaceResult.isEmpty()) continue;
            WorldUiSurfaceDefinition surface = surfaceResult.get();
            if (surface.canvasWidth() != anchor.canvasWidth()
                || surface.canvasHeight() != anchor.canvasHeight()) continue;
            var visibility = WorldUiVisibility.capture(anchor, renderOrigin, poseStack);
            if (!visibility.visible()) continue;
            WorldUiRenderContext context = new WorldUiRenderContext(
                poseStack, buffers, font, anchor, renderOrigin,
                packedLight, packedOverlay, visibility);
            WorldUiSurfaceDecorationRenderer.beforeContent(context, surface);
            renderers.render(target.definitionId(), context, state);
            WorldUiSurfaceDecorationRenderer.afterContent(context, surface,
                hovered.filter(hit -> hit.surface().id().equals(anchor.surfaceId()))
                    .orElse(null), target.definitionId(), target.controllerPos());
        }
    }

    private WorldUiWorldRenderer() {
    }
}
