package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.WorldUiController;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Objects;

/** Packaged base and rotating handle for a persistent two-position switch. */
public record WorldUiToggleComponent(ResourceLocation baseModel,
                                     ResourceLocation handleModel,
                                     int canvasWidth,
                                     int canvasHeight,
                                     double worldWidthMcpx,
                                     double worldHeightMcpx,
                                     WorldUiToggleAnimationSpec animation,
                                     WorldUiButtonModelFrame modelFrame) {
    private static final WorldUiButtonAnimationSpec CLICK_FEEDBACK =
        new WorldUiButtonAnimationSpec(0.04D, 0.08D, 0.0D);

    public WorldUiToggleComponent {
        Objects.requireNonNull(baseModel, "baseModel");
        Objects.requireNonNull(handleModel, "handleModel");
        if (baseModel.equals(handleModel)) {
            throw new IllegalArgumentException("toggle models must differ");
        }
        if (canvasWidth <= 0 || canvasHeight <= 0) {
            throw new IllegalArgumentException("toggle canvas must be positive");
        }
        requirePositive("worldWidthMcpx", worldWidthMcpx);
        requirePositive("worldHeightMcpx", worldHeightMcpx);
        Objects.requireNonNull(animation, "animation");
        modelFrame = Objects.requireNonNull(modelFrame, "modelFrame");
    }

    public WorldUiToggleInstance instance(String buttonId) {
        return new WorldUiToggleInstance(buttonId, this);
    }

    <C extends WorldUiController> WorldUiButtonSet.Builder<C> install(
        WorldUiButtonSet.Builder<C> builder, String buttonId,
        ResourceLocation actionId, WorldUiButtonSet.ButtonHandler<C> handler) {
        Objects.requireNonNull(builder, "builder");
        return builder.button(buttonId, this.canvasWidth, this.canvasHeight,
            actionId, handler, CLICK_FEEDBACK,
            WorldUiButtonHighlightStyle.THIN.canvasThickness(
                this.canvasWidth, this.canvasHeight,
                this.worldWidthMcpx, this.worldHeightMcpx),
            this.modelFrame.highlightClearanceMcpx() / 16.0D);
    }

    public double worldWidth() {
        return this.worldWidthMcpx / 16.0D;
    }

    public double worldHeight() {
        return this.worldHeightMcpx / 16.0D;
    }

    SurfaceAnchor place(BlockPos controllerPos, String buttonId,
                        Vec3 modelReferenceCenter, Vec3 right, Vec3 down,
                        Vec3 normal, Direction interactionFace) {
        return WorldUiButtonPlacement.toggle(controllerPos, buttonId, this,
            modelReferenceCenter, right, down, normal, interactionFace);
    }

    public List<ResourceLocation> models() {
        return List.of(this.baseModel, this.handleModel);
    }

    private static void requirePositive(String name, double value) {
        if (!Double.isFinite(value) || value <= 0.0D || value > 16.0D) {
            throw new IllegalArgumentException(name + " must be within 0..16");
        }
    }
}
