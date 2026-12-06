package cn.or15.cargoverse.worldui.slider;

import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.action.WorldUiActionContext;
import cn.or15.cargoverse.worldui.action.WorldUiActionRegistry;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Declarative slider group binding model instances to server-owned values. */
public final class WorldUiSliderSet<C extends WorldUiController> {
    private final ResourceLocation definitionId;
    private final Class<C> controllerType;
    private final List<Entry<C>> entries;

    private WorldUiSliderSet(ResourceLocation definitionId,
                             Class<C> controllerType,
                             List<Entry<C>> entries) {
        this.definitionId = definitionId;
        this.controllerType = controllerType;
        this.entries = List.copyOf(entries);
    }

    public static <C extends WorldUiController> Builder<C> builder(
        ResourceLocation definitionId, Class<C> controllerType) {
        return new Builder<>(definitionId, controllerType);
    }

    public List<WorldUiSurfaceDefinition> surfaces() {
        return this.entries.stream().map(entry -> WorldUiSurfaceDefinition.control(
            entry.instance.sliderId(), WorldUiSliderInstance.HIT_CANVAS_WIDTH,
            WorldUiSliderInstance.HIT_CANVAS_HEIGHT, entry.actionId)).toList();
    }

    public void register() {
        register(WorldUiSliderRegistry.GLOBAL, WorldUiActionRegistry.GLOBAL);
    }

    public void register(WorldUiSliderRegistry sliderRegistry,
                         WorldUiActionRegistry actionRegistry) {
        Objects.requireNonNull(sliderRegistry, "sliderRegistry");
        Objects.requireNonNull(actionRegistry, "actionRegistry");
        for (Entry<C> entry : this.entries) {
            sliderRegistry.register(new WorldUiSliderSpec(this.definitionId,
                entry.instance, entry.actionId));
            actionRegistry.register(entry.actionId,
                context -> begin(context, entry));
        }
    }

    private WorldUiActionResult begin(WorldUiActionContext context,
                                      Entry<C> entry) {
        if (!this.controllerType.isInstance(context.controller())) {
            return WorldUiActionResult.rejected();
        }
        C controller = this.controllerType.cast(context.controller());
        return WorldUiSliderSessionService.begin(context.player(), this.definitionId,
            this.controllerType, entry.instance, entry.getter, entry.setter,
            controller) != 0L ? WorldUiActionResult.success()
            : WorldUiActionResult.rejected();
    }

    @FunctionalInterface
    public interface ValueGetter<C extends WorldUiController> {
        double get(C controller);
    }

    @FunctionalInterface
    public interface ValueSetter<C extends WorldUiController> {
        boolean set(ServerPlayer player, C controller, double value);
    }

    private record Entry<C extends WorldUiController>(
        WorldUiSliderInstance instance, ResourceLocation actionId,
        ValueGetter<C> getter, ValueSetter<C> setter) {
    }

    public static final class Builder<C extends WorldUiController> {
        private final ResourceLocation definitionId;
        private final Class<C> controllerType;
        private final List<Entry<C>> entries = new ArrayList<>();
        private final Set<String> sliderIds = new HashSet<>();
        private final Set<ResourceLocation> actionIds = new HashSet<>();

        private Builder(ResourceLocation definitionId, Class<C> controllerType) {
            this.definitionId = Objects.requireNonNull(definitionId,
                "definitionId");
            this.controllerType = Objects.requireNonNull(controllerType,
                "controllerType");
        }

        public Builder<C> slider(WorldUiSliderInstance instance,
                                 ResourceLocation actionId,
                                 ValueGetter<C> getter,
                                 ValueSetter<C> setter) {
            Objects.requireNonNull(instance, "instance");
            Objects.requireNonNull(actionId, "actionId");
            Objects.requireNonNull(getter, "getter");
            Objects.requireNonNull(setter, "setter");
            if (!this.sliderIds.add(instance.sliderId())) {
                throw new IllegalArgumentException("Duplicate slider: "
                    + instance.sliderId());
            }
            if (!this.actionIds.add(actionId)) {
                throw new IllegalArgumentException("Duplicate slider action: "
                    + actionId);
            }
            this.entries.add(new Entry<>(instance, actionId, getter, setter));
            return this;
        }

        public WorldUiSliderSet<C> build() {
            if (this.entries.isEmpty()) {
                throw new IllegalStateException("A slider set cannot be empty");
            }
            return new WorldUiSliderSet<>(this.definitionId,
                this.controllerType, this.entries);
        }
    }
}
