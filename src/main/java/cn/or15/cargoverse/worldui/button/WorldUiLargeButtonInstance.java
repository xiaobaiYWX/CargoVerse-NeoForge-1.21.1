package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.WorldUiController;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

/** Named color and label selection of one packaged large button. */
public record WorldUiLargeButtonInstance(String buttonId,
                                         WorldUiLargeButtonComponent component,
                                         WorldUiLargeButtonColor color,
                                         Component label) {
    private static final int MAX_LABEL_CODE_POINTS = 16;

    public WorldUiLargeButtonInstance {
        if (Objects.requireNonNull(buttonId, "buttonId").isBlank()) {
            throw new IllegalArgumentException("buttonId must not be blank");
        }
        Objects.requireNonNull(component, "component");
        Objects.requireNonNull(color, "color");
        label = Objects.requireNonNull(label, "label").copy();
        if (label.getContents() instanceof PlainTextContents plainText) {
            String text = plainText.text();
            if (text.isBlank()) {
                throw new IllegalArgumentException(
                    "large button label must not be blank");
            }
            if (text.codePointCount(0, text.length()) > MAX_LABEL_CODE_POINTS) {
                throw new IllegalArgumentException(
                    "large button label exceeds 16 code points");
            }
        }
    }

    public <C extends WorldUiController> WorldUiButtonSet.Builder<C> install(
        WorldUiButtonSet.Builder<C> builder, ResourceLocation actionId,
        WorldUiButtonSet.ButtonHandler<C> handler) {
        return this.component.install(builder, this.buttonId, actionId, handler);
    }

    /** Places model, label, hit plane and highlight from one reference center. */
    public SurfaceAnchor place(BlockPos controllerPos,
                               Vec3 modelReferenceCenter,
                               Vec3 right, Vec3 down, Vec3 normal,
                               Direction interactionFace) {
        return this.component.place(controllerPos, this.buttonId,
            modelReferenceCenter, right, down, normal, interactionFace);
    }
}
