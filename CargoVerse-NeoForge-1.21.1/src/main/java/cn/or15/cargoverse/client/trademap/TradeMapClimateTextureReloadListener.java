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

/** Loads the five ground tiles and all deterministic vegetation variants. */
public final class TradeMapClimateTextureReloadListener extends
    SimplePreparableReloadListener<TradeMapClimateTextureSet> {
    public static final TradeMapClimateTextureReloadListener INSTANCE =
        new TradeMapClimateTextureReloadListener();

    private TradeMapClimateTextureReloadListener() {
    }

    @Override
    protected TradeMapClimateTextureSet prepare(ResourceManager resources,
                                                ProfilerFiller profiler) {
        TradeMapPatternMaterialPyramid[] grounds = new TradeMapPatternMaterialPyramid[
            TradeMapClimateTextures.GROUND_COUNT];
        for (int band = 0; band < grounds.length; band++) {
            ResourceLocation location = ResourceLocation.fromNamespaceAndPath(
                CargoVerseMod.MOD_ID,
                "textures/gui/trade_map/climate/ground/ground_d" + band + ".png");
            TradeMapPatternMaterial ground = loadGround(resources, location);
            grounds[band] = TradeMapPatternMaterialPyramid.generate(ground,
                TradeMapFillMaterials.MAX_MATERIAL_LOD);
        }

        TradeMapRgbaTexture[][] vegetation = new TradeMapRgbaTexture[
            TradeMapVegetationKind.values().length][];
        for (TradeMapVegetationKind kind : TradeMapVegetationKind.values()) {
            ResourceLocation[] locations = kind.textures();
            vegetation[kind.ordinal()] = new TradeMapRgbaTexture[locations.length];
            for (int variant = 0; variant < locations.length; variant++) {
                vegetation[kind.ordinal()][variant] = loadVegetation(resources,
                    locations[variant]);
            }
        }
        return new TradeMapClimateTextureSet(grounds, vegetation);
    }

    private static TradeMapPatternMaterial loadGround(ResourceManager resources,
                                                      ResourceLocation location) {
        Optional<Resource> resource = resources.getResource(location);
        if (resource.isEmpty()) {
            CargoVerseMod.LOGGER.warn("Missing trade-map ground pattern {}", location);
            return TradeMapPatternMaterial.transparent();
        }
        try {
            return readPattern(resource.get(), location);
        } catch (IOException | RuntimeException exception) {
            CargoVerseMod.LOGGER.warn("Unable to load trade-map ground pattern {}", location,
                exception);
            return TradeMapPatternMaterial.transparent();
        }
    }

    private static TradeMapPatternMaterial readPattern(Resource resource,
                                                       ResourceLocation location) throws IOException {
        try (InputStream stream = resource.open(); NativeImage image = NativeImage.read(stream)) {
            int width = image.getWidth();
            int height = image.getHeight();
            if (!TradeMapFillMaterials.supportedDimension(width)
                || !TradeMapFillMaterials.supportedDimension(height)) {
                throw new IOException("Trade-map ground pattern " + location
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
            return TradeMapPatternMaterial.fromArgbPixels(width, height, pixels);
        }
    }

    private static TradeMapRgbaTexture loadVegetation(ResourceManager resources,
                                                            ResourceLocation location) {
        Optional<Resource> resource = resources.getResource(location);
        if (resource.isEmpty()) {
            CargoVerseMod.LOGGER.warn("Missing trade-map vegetation pattern {}", location);
            return TradeMapRgbaTexture.missing();
        }
        try (InputStream stream = resource.get().open();
             NativeImage image = NativeImage.read(stream)) {
            int width = image.getWidth();
            int height = image.getHeight();
            if (width <= 0 || height <= 0
                || width > TradeMapClimateTextures.MAX_VEGETATION_SIZE
                || height > TradeMapClimateTextures.MAX_VEGETATION_SIZE) {
                throw new IOException("Vegetation dimensions must be no larger than "
                    + TradeMapClimateTextures.MAX_VEGETATION_SIZE + " pixels; got "
                    + width + "x" + height);
            }
            int[] pixels = new int[width * height];
            for (int z = 0; z < height; z++) {
                for (int x = 0; x < width; x++) {
                    pixels[z * width + x] = FastColor.ABGR32.fromArgb32(
                        image.getPixelRGBA(x, z));
                }
            }
            return TradeMapRgbaTexture.fromArgbPixels(width, height, pixels);
        } catch (IOException | RuntimeException exception) {
            CargoVerseMod.LOGGER.warn("Unable to load trade-map vegetation pattern {}",
                location, exception);
            return TradeMapRgbaTexture.missing();
        }
    }

    @Override
    protected void apply(TradeMapClimateTextureSet prepared,
                         ResourceManager resources, ProfilerFiller profiler) {
        TradeMapClimateTextures.install(prepared);
        CargoVerseMod.LOGGER.info("Loaded trade-map climate ground and vegetation patterns");
    }
}
