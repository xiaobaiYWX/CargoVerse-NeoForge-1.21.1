package cn.or15.cargoverse.client.gui;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/** UI-only fallback policy, with positive and negative texture lookups cached until reload. */
public final class CargoGoodIconResolver {
    public static final ResourceLocation NONE = ResourceLocation.fromNamespaceAndPath(
        "cargoverse", "textures/gui/cargo_goods/none.png");
    private final Function<ResourceLocation, Optional<Texture>> loader;
    private final Map<ResourceLocation, Optional<Texture>> textures = new HashMap<>();

    public CargoGoodIconResolver(Function<ResourceLocation, Optional<Texture>> loader) {
        this.loader = loader;
    }

    public Optional<Texture> resolve(@Nullable ResourceLocation icon) {
        if (icon != null) {
            var specific = texture(icon);
            if (specific.isPresent()) return specific;
        }
        return texture(NONE);
    }

    private Optional<Texture> texture(ResourceLocation location) {
        return textures.computeIfAbsent(location, loader);
    }

    public void clear() { textures.clear(); }

    public record Texture(ResourceLocation location, int width, int height) {
        public Texture {
            if (width <= 0 || height <= 0) throw new IllegalArgumentException("Invalid cargo icon dimensions");
        }
    }
}
