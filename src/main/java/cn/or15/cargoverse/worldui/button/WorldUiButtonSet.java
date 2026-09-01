package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.WorldUiRegion;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.action.WorldUiActionContext;
import cn.or15.cargoverse.worldui.action.WorldUiActionRegistry;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Declarative group of physical buttons. It creates CONTROL surfaces and binds
 * server-owned inputs to actions in one place.
 */
public final class WorldUiButtonSet<C extends WorldUiController> {
    private static final double DEFAULT_OUTLINE_THICKNESS = 0.25D;
    private static final double DEFAULT_OUTLINE_OUTWARD = 0.008D;
    private final Class<C> controllerType;
    private final List<Entry<C>> entries;

    private WorldUiButtonSet(Class<C> controllerType, List<Entry<C>> entries) {
        this.controllerType = controllerType;
        this.entries = List.copyOf(entries);
    }

    public static <C extends WorldUiController> Builder<C> builder(
        ResourceLocation definitionId, Class<C> controllerType) {
        return new Builder<>(definitionId, controllerType);
    }

    public List<WorldUiSurfaceDefinition> surfaces() {
        return this.entries.stream()
            .map(Entry::spec)
            .filter(button -> button.placement()
                == WorldUiButtonSpec.Placement.CONTROL_SURFACE)
            .map(button -> WorldUiSurfaceDefinition.control(
                button.surfaceId(), button.canvasWidth(), button.canvasHeight(),
                button.actionId()))
            .toList();
    }

    /** Interaction regions for a DISPLAY surface, declared by this same button set. */
    public List<WorldUiRegion> regions(String surfaceId) {
        Objects.requireNonNull(surfaceId, "surfaceId");
        return this.entries.stream()
            .map(Entry::spec)
            .filter(button -> button.placement()
                == WorldUiButtonSpec.Placement.DISPLAY_REGION)
            .filter(button -> button.surfaceId().equals(surfaceId))
            .map(button -> new WorldUiRegion(button.elementId(),
                button.bounds(), button.actionId()))
            .toList();
    }

    public List<WorldUiButtonSpec> buttons() {
        return this.entries.stream().map(Entry::spec).toList();
    }

    public void register() {
        register(WorldUiButtonRegistry.GLOBAL, WorldUiActionRegistry.GLOBAL);
    }

    public void register(WorldUiButtonRegistry buttonRegistry,
                         WorldUiActionRegistry actionRegistry) {
        Objects.requireNonNull(buttonRegistry, "buttonRegistry");
        Objects.requireNonNull(actionRegistry, "actionRegistry");
        for (Entry<C> entry : this.entries) {
            buttonRegistry.register(entry.spec());
            actionRegistry.register(entry.spec().actionId(),
                context -> execute(context, entry.handler()));
        }
    }

    private WorldUiActionResult execute(WorldUiActionContext context,
                                        ButtonHandler<C> handler) {
        if (!this.controllerType.isInstance(context.controller())) {
            return WorldUiActionResult.rejected();
        }
        return handler.handle(context,
            this.controllerType.cast(context.controller()));
    }

    @FunctionalInterface
    public interface ButtonHandler<C extends WorldUiController> {
        WorldUiActionResult handle(WorldUiActionContext context, C controller);
    }

    private record Entry<C extends WorldUiController>(WorldUiButtonSpec spec,
                                                       ButtonHandler<C> handler) {
        private Entry {
            Objects.requireNonNull(spec, "spec");
            Objects.requireNonNull(handler, "handler");
        }
    }

    public static final class Builder<C extends WorldUiController> {
        private final ResourceLocation definitionId;
        private final Class<C> controllerType;
        private final List<Entry<C>> entries = new ArrayList<>();
        private final Set<String> elementKeys = new HashSet<>();
        private final Set<String> controlSurfaceIds = new HashSet<>();
        private final Set<ResourceLocation> actionIds = new HashSet<>();

        private Builder(ResourceLocation definitionId, Class<C> controllerType) {
            this.definitionId = Objects.requireNonNull(definitionId, "definitionId");
            this.controllerType = Objects.requireNonNull(controllerType,
                "controllerType");
        }

        Builder<C> button(String surfaceId, int canvasWidth,
                          int canvasHeight, ResourceLocation actionId,
                          ButtonHandler<C> handler) {
            return button(surfaceId, canvasWidth, canvasHeight, actionId,
                handler, WorldUiButtonAnimationSpec.DEFAULT);
        }

        Builder<C> button(String surfaceId, int canvasWidth,
                          int canvasHeight, ResourceLocation actionId,
                          ButtonHandler<C> handler,
                          WorldUiButtonAnimationSpec animation) {
            return button(surfaceId, canvasWidth, canvasHeight, actionId,
                handler, animation, DEFAULT_OUTLINE_THICKNESS);
        }

        Builder<C> button(String surfaceId, int canvasWidth,
                          int canvasHeight, ResourceLocation actionId,
                          ButtonHandler<C> handler,
                          WorldUiButtonAnimationSpec animation,
                          double hoverOutlineThickness) {
            return button(surfaceId, canvasWidth, canvasHeight, actionId,
                handler, animation, hoverOutlineThickness,
                DEFAULT_OUTLINE_OUTWARD);
        }

        Builder<C> button(String surfaceId, int canvasWidth,
                          int canvasHeight, ResourceLocation actionId,
                          ButtonHandler<C> handler,
                          WorldUiButtonAnimationSpec animation,
                          double hoverOutlineThickness,
                          double hoverOutlineOutward) {
            WorldUiButtonSpec spec = new WorldUiButtonSpec(this.definitionId,
                surfaceId, surfaceId, canvasWidth, canvasHeight,
                new SurfaceRect(0, 0, canvasWidth, canvasHeight),
                WorldUiButtonSpec.Placement.CONTROL_SURFACE,
                actionId, animation, hoverOutlineThickness,
                hoverOutlineOutward);
            return add(spec, handler);
        }

        public Builder<C> region(String surfaceId, int canvasWidth,
                                 int canvasHeight, String elementId,
                                 SurfaceRect bounds, ResourceLocation actionId,
                                 ButtonHandler<C> handler) {
            return region(surfaceId, canvasWidth, canvasHeight, elementId,
                bounds, actionId, handler, WorldUiButtonAnimationSpec.DEFAULT);
        }

        public Builder<C> region(String surfaceId, int canvasWidth,
                                 int canvasHeight, String elementId,
                                 SurfaceRect bounds, ResourceLocation actionId,
                                 ButtonHandler<C> handler,
                                 WorldUiButtonAnimationSpec animation) {
            WorldUiButtonSpec spec = new WorldUiButtonSpec(this.definitionId,
                surfaceId, elementId, canvasWidth, canvasHeight, bounds,
                WorldUiButtonSpec.Placement.DISPLAY_REGION,
                actionId, animation, DEFAULT_OUTLINE_THICKNESS,
                DEFAULT_OUTLINE_OUTWARD);
            return add(spec, handler);
        }

        private Builder<C> add(WorldUiButtonSpec spec,
                               ButtonHandler<C> handler) {
            String elementKey = spec.surfaceId() + "/" + spec.elementId();
            if (this.elementKeys.contains(elementKey)) {
                throw new IllegalArgumentException("Duplicate button element: "
                    + elementKey);
            }
            if (this.actionIds.contains(spec.actionId())) {
                throw new IllegalArgumentException("Duplicate button action: "
                    + spec.actionId());
            }
            WorldUiButtonSpec sameSurface = this.entries.stream()
                .map(Entry::spec)
                .filter(existing -> existing.surfaceId().equals(spec.surfaceId()))
                .findFirst().orElse(null);
            if (sameSurface != null
                && (sameSurface.canvasWidth() != spec.canvasWidth()
                || sameSurface.canvasHeight() != spec.canvasHeight())) {
                throw new IllegalArgumentException("Button canvas mismatch on surface: "
                    + spec.surfaceId());
            }
            if (spec.placement() == WorldUiButtonSpec.Placement.CONTROL_SURFACE) {
                if (sameSurface != null || this.controlSurfaceIds.contains(spec.surfaceId())) {
                    throw new IllegalArgumentException("Duplicate button surface: "
                        + spec.surfaceId());
                }
            } else {
                if (this.controlSurfaceIds.contains(spec.surfaceId())) {
                    throw new IllegalArgumentException("Button surface is already a control: "
                        + spec.surfaceId());
                }
                boolean overlaps = this.entries.stream()
                    .map(Entry::spec)
                    .filter(existing -> existing.surfaceId().equals(spec.surfaceId()))
                    .anyMatch(existing -> existing.bounds().intersects(spec.bounds()));
                if (overlaps) {
                    throw new IllegalArgumentException("Button regions overlap on surface: "
                        + spec.surfaceId());
                }
            }
            this.elementKeys.add(elementKey);
            this.actionIds.add(spec.actionId());
            if (spec.placement() == WorldUiButtonSpec.Placement.CONTROL_SURFACE) {
                this.controlSurfaceIds.add(spec.surfaceId());
            }
            this.entries.add(new Entry<>(spec, handler));
            return this;
        }

        public WorldUiButtonSet<C> build() {
            if (this.entries.isEmpty()) {
                throw new IllegalStateException("A button set cannot be empty");
            }
            return new WorldUiButtonSet<>(this.controllerType, this.entries);
        }
    }
}
