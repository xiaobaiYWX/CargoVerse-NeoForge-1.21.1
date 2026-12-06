package cn.or15.cargoverse.client.handbook;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HandbookLibraryTest {
    @Test void languagesResolvePerArticleAndOrderTiesUseStableIds() {
        var sources = Map.of(
            source("zh_cn/containers/a"), "---\norder: 1\n---\n# 中文\n正文",
            source("en_us/containers/a"), "---\norder: 1\n---\n# English\nBody",
            source("zh_cn/containers/b"), "---\norder: 1\n---\n# 回退\n正文",
            source("fr_fr/containers/c"), "# Français\nTexte");
        var library = HandbookLibrary.load(sources);
        assertTrue(library.diagnostics().isEmpty());
        var entries = library.view("en_us").entries(HandbookCategory.CONTAINERS);
        assertEquals(2, entries.size());
        assertEquals("English", entries.getFirst().title());
        assertEquals("回退", entries.getLast().title());
        assertEquals(3, library.view("fr_fr").entries(HandbookCategory.CONTAINERS).size());
        assertEquals("中文", library.view("de_de").get(ResourceLocation.parse("test:containers/a")).title());
    }

    @Test void badArticlesDoNotHideValidArticlesAndMissingLinksAreDiagnosed() {
        var library = HandbookLibrary.load(Map.of(
            source("zh_cn/containers/a"), "# A\n[Missing](entry:test:containers/missing)",
            source("zh_cn/containers/b"), "## No title\nBody",
            source("zh_cn/unknown/c"), "# C\nBody"));
        assertEquals(2, library.view("zh_cn").documents().size());
        assertTrue(library.view("zh_cn").get(ResourceLocation.parse("test:containers/b")).hasErrors());
        assertTrue(library.diagnostics().stream().anyMatch(message -> message.contains("Missing entry")));
        assertTrue(library.diagnostics().stream().anyMatch(message -> message.contains("Unknown encyclopedia category")));
    }

    @Test void builtInArticlesHaveValidMarkupLinksAndImages() throws IOException {
        Path assets = Path.of("src/main/resources/assets/cargoverse");
        Map<ResourceLocation, String> sources = builtInSources(assets);
        var library = HandbookLibrary.load(sources);
        assertTrue(library.diagnostics().isEmpty(), library.diagnostics().toString());
        var view = library.view("zh_cn");
        for (HandbookCategory category : HandbookCategory.values()) assertFalse(view.entries(category).isEmpty(), category.id());
        var images = new HashMap<ResourceLocation, HandbookLayout.ImageInfo>();
        for (ResourceLocation source : sources.keySet()) {
            String relative = source.getPath().substring(HandbookLibrary.ROOT.length());
            String language = relative.substring(0, relative.indexOf('/'));
            var translated = library.view(language);
            var article = translated.documents().values().stream()
                .filter(document -> document.source().equals(source)).findFirst().orElseThrow();
            for (var block : article.blocks()) {
                if (block instanceof HandbookDocument.Text text) {
                    for (var span : text.spans()) {
                        if (span.link() != null && !span.ponder()) assertNotNull(translated.get(span.link()), source + ": " + span.link());
                    }
                } else if (block instanceof HandbookDocument.Image image && !images.containsKey(image.texture())) {
                    Path path = assets.getParent().resolve(image.texture().getNamespace()).resolve(image.texture().getPath());
                    assertTrue(Files.isRegularFile(path), image.texture().toString());
                    assertTrue(Files.size(path) <= 8 * 1024 * 1024, path.toString());
                    var picture = ImageIO.read(path.toFile());
                    assertNotNull(picture, path.toString());
                    assertTrue(picture.getWidth() <= 4096 && picture.getHeight() <= 4096
                        && (long) picture.getWidth() * picture.getHeight() <= 4_194_304, path.toString());
                    images.put(image.texture(), new HandbookLayout.ImageInfo(picture.getWidth(), picture.getHeight(), false));
                }
            }
            var layout = new HandbookPaginator(HandbookPaginatorTest.FONT, images::get).layout(article);
            assertTrue(layout.diagnostics().isEmpty(), source + ": " + layout.diagnostics());
            HandbookPaginatorTest.assertWithinPage(layout);
        }
    }

    @Test void builtInTextStaysWithinTheRuntimeResourceBudget() throws IOException {
        var sources = builtInSources(Path.of("src/main/resources/assets/cargoverse"));
        assertFalse(sources.isEmpty());
        assertTrue(sources.size() <= HandbookClient.MAX_RESOURCES);
        long total = 0;
        for (var entry : sources.entrySet()) {
            int bytes = entry.getValue().getBytes(StandardCharsets.UTF_8).length;
            assertTrue(bytes <= HandbookMarkdown.MAX_BYTES, entry.getKey().toString());
            total += bytes;
        }
        assertTrue(total <= HandbookClient.MAX_TOTAL_BYTES);
    }

    private static Map<ResourceLocation, String> builtInSources(Path assets) throws IOException {
        Map<ResourceLocation, String> sources = new LinkedHashMap<>();
        try (var paths = Files.walk(assets.resolve("handbook/entries"))) {
            for (Path path : paths.filter(path -> path.toString().endsWith(".md")).sorted().toList()) {
                sources.put(ResourceLocation.fromNamespaceAndPath("cargoverse",
                    assets.relativize(path).toString().replace('\\', '/')), Files.readString(path));
            }
        }
        return sources;
    }

    static ResourceLocation source(String path) { return ResourceLocation.parse("test:handbook/entries/" + path + ".md"); }
}
