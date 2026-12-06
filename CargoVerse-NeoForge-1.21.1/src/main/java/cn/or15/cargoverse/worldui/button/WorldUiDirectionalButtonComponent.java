package cn.or15.cargoverse.worldui.button;

import java.util.Objects;

/**
 * Direction-required facade for an arrow-bearing momentary button.
 * Fixed-orientation terminal buttons continue to expose the base component.
 */
public final class WorldUiDirectionalButtonComponent {
    private final WorldUiButtonComponent component;

    WorldUiDirectionalButtonComponent(WorldUiButtonComponent component) {
        this.component = Objects.requireNonNull(component, "component");
    }

    public WorldUiButtonInstance instance(String buttonId,
                                          WorldUiButtonDirection direction) {
        return this.component.instance(buttonId, direction);
    }

    WorldUiButtonComponent component() {
        return this.component;
    }
}
