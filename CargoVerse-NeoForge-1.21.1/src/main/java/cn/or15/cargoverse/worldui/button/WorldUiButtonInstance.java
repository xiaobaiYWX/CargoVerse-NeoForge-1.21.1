package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.WorldUiController;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

/**
 * One named placement of a packaged physical button. Business code retains
 * this object instead of rebuilding model, hit box and animation metadata.
 */
public record WorldUiButtonInstance(String buttonId,
                                    WorldUiButtonComponent component,
                                    WorldUiButtonDirection direction) {
    public WorldUiButtonInstance {
        if (Objects.requireNonNull(buttonId, "buttonId").isBlank()) {
            throw new IllegalArgumentException("buttonId must not be blank");
        }
        Objects.requireNonNull(component, "component");
        Objects.requireNonNull(direction, "direction");
    }

    public <C extends WorldUiController> WorldUiButtonSet.Builder<C> install(
        WorldUiButtonSet.Builder<C> builder, ResourceLocation actionId,
        WorldUiButtonSet.ButtonHandler<C> handler) {
        return this.component.install(builder, this.buttonId, this.direction,
            actionId, handler);
    }

    /** Places model, hit plane and highlight from one model reference center. */
    public SurfaceAnchor place(BlockPos controllerPos,
                               Vec3 modelReferenceCenter,
                               Vec3 right, Vec3 down, Vec3 normal,
                               Direction interactionFace) {
        return this.component.place(controllerPos, this.buttonId,
            this.direction, modelReferenceCenter, right, down, normal,
            interactionFace);
    }
}
