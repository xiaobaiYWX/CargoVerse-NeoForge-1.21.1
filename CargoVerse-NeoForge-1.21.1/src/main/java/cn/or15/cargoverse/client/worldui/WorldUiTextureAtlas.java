package cn.or15.cargoverse.client.worldui;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.TextureAtlasHolder;
import net.minecraft.resources.ResourceLocation;

/** Runtime stitching reuses original PNGs/resource packs; ordinary screen rendering is unchanged. */
public final class WorldUiTextureAtlas extends TextureAtlasHolder {
    private static final ResourceLocation ATLAS = ResourceLocation.parse("cargoverse:textures/atlas/world_ui.png");
    private static final ResourceLocation SOURCES = ResourceLocation.parse("cargoverse:world_ui");
    private static final Map<ResourceLocation, ResourceLocation> IDS = new HashMap<>();
    private static WorldUiTextureAtlas instance;

    private WorldUiTextureAtlas(TextureManager manager) { super(manager, ATLAS, SOURCES); }

    public static WorldUiTextureAtlas create(TextureManager manager) {
        instance = new WorldUiTextureAtlas(manager);
        return instance;
    }

    static TextureAtlasSprite sprite(ResourceLocation texture) {
        if (instance == null || !eligible(texture)) return null;
        var id = IDS.computeIfAbsent(texture, WorldUiTextureAtlas::spriteId);
        var sprite = instance.getSprite(id);
        return sprite.contents().name().equals(id) ? sprite : null;
    }

    static boolean eligible(ResourceLocation texture) {
        String path = texture.getPath();
        return texture.equals(ResourceLocation.withDefaultNamespace("textures/misc/white.png"))
            || texture.getNamespace().equals("cargoverse") && path.endsWith(".png")
            && (path.startsWith("textures/gui/instruments/") || path.startsWith("textures/gui/world_ui/border/"));
    }

    static ResourceLocation spriteId(ResourceLocation texture) {
        String path = texture.getPath();
        return ResourceLocation.fromNamespaceAndPath(texture.getNamespace(), path.substring(9, path.length() - 4));
    }
}
