package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.CargoVerseMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.FastColor;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

/** Loads explored and unexplored parchment images into immutable CPU-side materials. */
public final class TradeMapFillMaterialReloadListener extends
    SimplePreparableReloadListener<TradeMapFillMaterialSet> {
    public static final TradeMapFillMaterialReloadListener INSTANCE =
        new TradeMapFillMaterialReloadListener();

    private TradeMapFillMaterialReloadListener() {
    }

    @Override
    protected TradeMapFillMaterialSet prepare(
        ResourceManager resourceManager, ProfilerFiller profiler) {
        TradeMapFillMaterial explored = load(resourceManager,
            TradeMapFillMaterials.exploredTextureLocation(),
            TradeMapFillMaterials.FALLBACK_PARCHMENT);
        TradeMapFillMaterial unexploredBase = load(resourceManager,
            TradeMapFillMaterials.unexploredTextureLocation(),
            TradeMapFillMaterials.FALLBACK_UNEXPLORED_PARCHMENT);
        TradeMapFillMaterial[] overrides = new TradeMapFillMaterial[
            TradeMapFillMaterials.MAX_MATERIAL_LOD + 1];
        for (int lod = 1; lod <= TradeMapFillMaterials.MAX_MATERIAL_LOD; lod++) {
            int expectedWidth = Math.max(1, unexploredBase.width() >> lod);
            int expectedHeight = Math.max(1, unexploredBase.height() >> lod);
            overrides[lod] = loadOptional(resourceManager,
                TradeMapFillMaterials.unexploredTextureLocation(lod),
                TradeMapFillMaterials.FALLBACK_UNEXPLORED_PARCHMENT,
                expectedWidth, expectedHeight).orElse(null);
        }
        TradeMapFillMaterialPyramid unexplored =
            TradeMapFillMaterialPyramid.withOverrides(unexploredBase, overrides,
                TradeMapFillMaterials.MAX_MATERIAL_LOD);
        return new TradeMapFillMaterialSet(explored, unexplored);
    }

    private static TradeMapFillMaterial load(ResourceManager resourceManager,
                                             ResourceLocation location,
                                             int fallbackArgb) {
        Optional<Resource> resource = resourceManager.getResource(location);
        if (resource.isEmpty()) {
            CargoVerseMod.LOGGER.warn(
                "Missing trade-map parchment texture {}; using fallback color", location);
            return TradeMapFillMaterial.solid(fallbackArgb);
        }
        try {
            return readMaterial(resource.get(), location, fallbackArgb);
        } catch (IOException | RuntimeException exception) {
            CargoVerseMod.LOGGER.warn(
                "Unable to load trade-map parchment texture {}; using fallback color",
                location, exception);
            return TradeMapFillMaterial.solid(fallbackArgb);
        }
    }

    private static Optional<TradeMapFillMaterial> loadOptional(
        ResourceManager resourceManager, ResourceLocation location, int fallbackArgb,
        int expectedWidth, int expectedHeight) {
        Optional<Resource> resource = resourceManager.getResource(location);
        if (resource.isEmpty()) return Optional.empty();
        try {
            TradeMapFillMaterial material = readMaterial(resource.get(), location,
                fallbackArgb);
            if (material.width() != expectedWidth || material.height() != expectedHeight) {
                throw new IOException("Trade-map LOD texture " + location + " must be "
                    + expectedWidth + "x" + expectedHeight + " pixels; got "
                    + material.width() + "x" + material.height());
            }
            return Optional.of(material);
        } catch (IOException | RuntimeException exception) {
            CargoVerseMod.LOGGER.warn(
                "Unable to load optional trade-map LOD texture {}; generating it from the previous level",
                location, exception);
            return Optional.empty();
        }
    }

    @Override
    protected void apply(TradeMapFillMaterialSet materials,
                         ResourceManager resourceManager, ProfilerFiller profiler) {
        TradeMapFillMaterials.install(materials);
        CargoVerseMod.LOGGER.info("Loaded explored trade-map texture and unexplored LOD chain");
    }

    static TradeMapFillMaterial readMaterial(Resource resource,
                                             ResourceLocation location,
                                             int fallbackArgb) throws IOException {
        try (InputStream stream = resource.open(); NativeImage image = NativeImage.read(stream)) {
            int width = image.getWidth();
            int height = image.getHeight();
            if (!TradeMapFillMaterials.supportedDimension(width)
                || !TradeMapFillMaterials.supportedDimension(height)) {
                throw new IOException("Trade-map fill texture " + location
                    + " must use power-of-two dimensions no larger than "
                    + TradeMapFillMaterials.MAX_TEXTURE_SIZE + " pixels; got "
                    + width + "x" + height);
            }
            int[] pixels = new int[width * height];
            for (int z = 0; z < height; z++) {
                for (int x = 0; x < width; x++) {
                    pixels[z * width + x] = FastColor.ABGR32.fromArgb32(
                        image.getPixelRGBA(x, z));
                }
            }
            return TradeMapFillMaterial.fromArgbPixels(width, height, pixels, fallbackArgb);
        }
    }
}
