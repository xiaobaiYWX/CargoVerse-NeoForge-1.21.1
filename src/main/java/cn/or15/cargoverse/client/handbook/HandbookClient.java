package cn.or15.cargoverse.client.handbook;

import cn.or15.cargoverse.CargoVerseMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Client resource lifecycle and bounded, lazy measurement caches. No network or world access. */
public final class HandbookClient extends SimplePreparableReloadListener<HandbookLibrary> {
    public static final HandbookClient INSTANCE = new HandbookClient();
    public static final int MAX_RESOURCES = 1024;
    public static final int MAX_TOTAL_BYTES = 8 * 1024 * 1024;
    private HandbookLibrary library = HandbookLibrary.EMPTY;
    private HandbookLibrary.View view = library.view("zh_cn");
    private String language = "";
    private long revision;
    private Font measuredFont;
    private final Map<ResourceLocation, HandbookLayout.ImageInfo> imageSizes = new HashMap<>();
    private final Map<ResourceLocation, HandbookLayout> layouts = new LinkedHashMap<>(16, 0.75F, true);

    private HandbookClient() { }

    @Override
    protected HandbookLibrary prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, String> sources = new LinkedHashMap<>();
        int total = 0;
        var resources = manager.listResources("handbook/entries", location -> location.getPath().endsWith(".md"));
        if (resources.size() > MAX_RESOURCES) {
            CargoVerseMod.LOGGER.error("Handbook has more than {} resources; refusing incomplete library", MAX_RESOURCES);
            return HandbookLibrary.EMPTY;
        }
        for (var entry : resources.entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()) {
            try (var stream = entry.getValue().open()) {
                byte[] data = stream.readNBytes(HandbookMarkdown.MAX_BYTES + 1);
                if (data.length > HandbookMarkdown.MAX_BYTES) {
                    // Preserve an accessible error article without retaining the oversized data.
                    CargoVerseMod.LOGGER.warn("Handbook {}: file exceeds 128 KiB", entry.getKey());
                    sources.put(entry.getKey(), "# Article load error\n\n> [!WARNING]\n> File exceeds 128 KiB.");
                    continue;
                }
                total += data.length;
                if (total > MAX_TOTAL_BYTES) {
                    CargoVerseMod.LOGGER.error("Handbook exceeds 8 MiB of source text; refusing incomplete library");
                    return HandbookLibrary.EMPTY;
                }
                String text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(data)).toString();
                sources.put(entry.getKey(), text);
            } catch (IOException exception) {
                CargoVerseMod.LOGGER.warn("Unable to read handbook article {}", entry.getKey(), exception);
                sources.put(entry.getKey(), "# Article load error\n\n> [!WARNING]\n> Unable to read UTF-8 resource.");
            }
        }
        return HandbookLibrary.load(sources);
    }

    @Override
    protected void apply(HandbookLibrary loaded, ResourceManager manager, ProfilerFiller profiler) {
        library = loaded;
        language = "";
        layouts.clear(); imageSizes.clear(); measuredFont = null;
        revision++;
        loaded.diagnostics().stream().limit(200).forEach(message -> CargoVerseMod.LOGGER.warn("Handbook: {}", message));
        if (loaded.diagnostics().size() > 200) CargoVerseMod.LOGGER.warn("Handbook: {} additional diagnostics omitted",
            loaded.diagnostics().size() - 200);
        for (var document : loaded.view(Minecraft.getInstance().options.languageCode).documents().values()) {
            if (document.icon() != null && !net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(document.icon())) {
                CargoVerseMod.LOGGER.warn("Handbook {}: missing item icon {}; using book", document.source(), document.icon());
            }
        }
    }

    public HandbookLibrary.View view() {
        String selected = Minecraft.getInstance().options.languageCode;
        if (!selected.equals(language)) {
            language = selected; view = library.view(language); layouts.clear(); revision++;
        }
        return view;
    }

    public long revision() { view(); return revision; }

    public HandbookLayout layout(ResourceLocation id, Font font) {
        HandbookDocument document = view().get(id);
        if (document == null) return null;
        if (font != measuredFont) { measuredFont = font; layouts.clear(); }
        HandbookLayout cached = layouts.get(id);
        if (cached != null) return cached;
        var metrics = new HandbookTextLayout.Metrics() {
            @Override public int width(String text, boolean bold, boolean code) {
                return font.width(Component.literal(text).withStyle(Style.EMPTY.withBold(bold)));
            }
            @Override public int lineHeight() { return font.lineHeight; }
            @Override public String noteLabel(boolean warning, boolean continued) {
                String prefix = HandbookCategory.LANGUAGE_PREFIX;
                String value = Component.translatable(prefix + (warning ? "warning" : "note")).getString();
                return continued ? value + Component.translatable(prefix + "continued").getString() : value;
            }
        };
        HandbookLayout built = new HandbookPaginator(metrics, this::imageInfo).layout(document);
        built.diagnostics().forEach(message -> CargoVerseMod.LOGGER.warn("Handbook {}: {}", document.source(), message));
        if (layouts.size() >= 96) layouts.remove(layouts.keySet().iterator().next());
        layouts.put(id, built);
        return built;
    }

    private HandbookLayout.ImageInfo imageInfo(ResourceLocation texture) {
        return imageSizes.computeIfAbsent(texture, this::measureImage);
    }

    private HandbookLayout.ImageInfo measureImage(ResourceLocation texture) {
        byte[] data;
        try (var stream = Minecraft.getInstance().getResourceManager().open(texture)) {
            data = stream.readNBytes(8 * 1024 * 1024 + 1);
            if (data.length > 8 * 1024 * 1024) return HandbookLayout.ImageInfo.MISSING;
        } catch (IOException exception) { return HandbookLayout.ImageInfo.MISSING; }
        // Read dimensions before decoding: a malicious huge PNG must not cause a huge allocation.
        var readers = ImageIO.getImageReadersByFormatName("png");
        if (!readers.hasNext()) return HandbookLayout.ImageInfo.MISSING;
        var reader = readers.next();
        try (var stream = new ByteArrayInputStream(data);
             var input = new MemoryCacheImageInputStream(stream)) {
            reader.setInput(input, true, true);
            int width = reader.getWidth(0), height = reader.getHeight(0);
            if (width < 1 || height < 1 || width > 4096 || height > 4096 || (long) width * height > 4_194_304) {
                throw new IOException("PNG exceeds 4096px or 4M pixels");
            }
        } catch (IOException | RuntimeException exception) {
            return HandbookLayout.ImageInfo.MISSING;
        } finally { reader.dispose(); }
        // Validate once, close the CPU buffer immediately; GUI drawing uses the normal texture manager.
        try (var stream = new ByteArrayInputStream(data);
             NativeImage image = NativeImage.read(stream)) {
            return new HandbookLayout.ImageInfo(image.getWidth(), image.getHeight(), false);
        } catch (IOException | RuntimeException exception) {
            return HandbookLayout.ImageInfo.MISSING;
        }
    }
}
