package cn.or15.cargoverse.cargo.data;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Client presentation only: never part of a cargo's authoritative runtime snapshot. */
public record ItemCargoPresentation(String displayName, @Nullable ResourceLocation icon) {
    public ItemCargoPresentation {
        if (displayName == null || displayName.isBlank() || displayName.length() > ItemCargoPresentationCatalog.MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException("Invalid cargo good display_name");
        }
        validateIcon(icon);
    }

    public static void validateIcon(@Nullable ResourceLocation icon) {
        if (icon == null) return;
        String path = icon.getPath();
        if (icon.toString().length() > ItemCargoPresentationCatalog.MAX_TEXT_LENGTH
            || !path.startsWith("textures/") || !path.endsWith(".png")
            || path.contains("//")) {
            throw new IllegalArgumentException("Cargo good icon must be a textures/.../*.png resource ID: " + icon);
        }
        for (String part : path.split("/")) {
            if (part.equals(".") || part.equals("..")) {
                throw new IllegalArgumentException("Cargo good icon cannot contain relative path segments: " + icon);
            }
        }
    }
}
