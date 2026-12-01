package cn.or15.cargoverse.client.handbook;

import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.EnumMap;

/** Resource-pack precedence is resolved by ResourceManager before these sources arrive. */
public final class HandbookLibrary {
    public static final HandbookLibrary EMPTY = new HandbookLibrary(Map.of(), List.of());
    public static final String ROOT = "handbook/entries/";
    private final Map<ResourceLocation, Map<String, HandbookDocument>> versions;
    private final List<String> diagnostics;

    private HandbookLibrary(Map<ResourceLocation, Map<String, HandbookDocument>> versions, List<String> diagnostics) {
        this.versions = Map.copyOf(versions);
        this.diagnostics = List.copyOf(diagnostics);
    }

    public static HandbookLibrary load(Map<ResourceLocation, String> sources) {
        Map<ResourceLocation, Map<String, HandbookDocument>> versions = new LinkedHashMap<>();
        List<String> diagnostics = new ArrayList<>();
        sources.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            ResourceLocation source = entry.getKey();
            String path = source.getPath();
            if (!path.startsWith(ROOT) || !path.endsWith(".md")) {
                diagnostics.add(source + ":1: Invalid article resource path"); return;
            }
            String relative = path.substring(ROOT.length(), path.length() - 3);
            int slash = relative.indexOf('/');
            if (slash < 1 || slash == relative.length() - 1) {
                diagnostics.add(source + ":1: Expected language/category/article.md"); return;
            }
            String language = relative.substring(0, slash);
            String article = relative.substring(slash + 1);
            int categoryEnd = article.indexOf('/');
            HandbookCategory category = categoryEnd > 0 ? HandbookCategory.byId(article.substring(0, categoryEnd)) : null;
            if (category == null) {
                diagnostics.add(source + ":1: Unknown encyclopedia category"); return;
            }
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(source.getNamespace(), article);
            HandbookDocument document = HandbookMarkdown.parse(id, source, category, entry.getValue());
            versions.computeIfAbsent(id, ignored -> new LinkedHashMap<>()).put(language, document);
            document.diagnostics().forEach(diagnostic -> diagnostics.add(source + ":" + diagnostic.line()
                + ": " + (diagnostic.error() ? "ERROR " : "WARN ") + diagnostic.message()));
        });
        Map<ResourceLocation, Map<String, HandbookDocument>> immutable = new LinkedHashMap<>();
        versions.forEach((id, translations) -> immutable.put(id, Map.copyOf(translations)));
        // Check all translations once at reload, never once per frame.
        for (var translations : immutable.values()) {
            for (var document : translations.values()) {
                for (var block : document.blocks()) {
                    if (!(block instanceof HandbookDocument.Text text)) continue;
                    for (var span : text.spans()) {
                        if (span.link() != null && !span.ponder() && !immutable.containsKey(span.link())) {
                            diagnostics.add(document.source() + ":" + block.line() + ": Missing entry " + span.link());
                        }
                    }
                }
            }
        }
        return new HandbookLibrary(immutable, diagnostics);
    }

    public List<String> diagnostics() { return diagnostics; }

    public View view(String language) {
        var fallbacks = new LinkedHashSet<>(List.of(language, "zh_cn", "en_us"));
        Map<ResourceLocation, HandbookDocument> selected = new LinkedHashMap<>();
        versions.forEach((id, translations) -> {
            for (String candidate : fallbacks) {
                if (translations.containsKey(candidate)) { selected.put(id, translations.get(candidate)); break; }
            }
        });
        return new View(Map.copyOf(selected));
    }

    public static final class View {
        private final Map<ResourceLocation, HandbookDocument> documents;
        private final Map<HandbookCategory, List<HandbookDocument>> categories;
        public View(Map<ResourceLocation, HandbookDocument> documents) {
            this.documents = Map.copyOf(documents);
            var groups = new EnumMap<HandbookCategory, List<HandbookDocument>>(HandbookCategory.class);
            for (HandbookCategory category : HandbookCategory.values()) {
                groups.put(category, documents.values().stream().filter(document -> document.category() == category)
                    .sorted(Comparator.comparingInt(HandbookDocument::order).thenComparing(document -> document.id().toString())).toList());
            }
            categories = Map.copyOf(groups);
        }
        public Map<ResourceLocation, HandbookDocument> documents() { return documents; }
        public HandbookDocument get(ResourceLocation id) { return documents.get(id); }
        public List<HandbookDocument> entries(HandbookCategory category) {
            return categories.getOrDefault(category, List.of());
        }
    }
}
