package cn.or15.cargoverse.client.handbook;

import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.HashMap;
import java.util.Map;

import static cn.or15.cargoverse.client.handbook.HandbookDocument.*;
import static cn.or15.cargoverse.client.handbook.HandbookLayout.*;
import static cn.or15.cargoverse.client.handbook.HandbookTextLayout.*;

/** Greedy block flow, with explicit progress guarantees and no silent body truncation. */
public final class HandbookPaginator {
    private final Metrics metrics;
    private final Function<ResourceLocation, ImageInfo> images;
    private final List<Page> pages = new ArrayList<>();
    private List<Element> elements = new ArrayList<>();
    private final List<String> diagnostics = new ArrayList<>();
    private int y;
    private int gap;
    private boolean breakBefore;
    private final int step;
    private String contentKey = "error";
    private final Map<String, Integer> occurrences = new HashMap<>();

    public HandbookPaginator(Metrics metrics, Function<ResourceLocation, ImageInfo> images) {
        this.metrics = metrics; this.images = images;
        step = metrics.lineHeight() + 2;
        if (step < 1 || step > (BODY_HEIGHT - 8) / 2) throw new IllegalArgumentException("Font is too tall for handbook pages");
    }

    public HandbookLayout layout(HandbookDocument document) {
        pages.clear(); elements = new ArrayList<>(); diagnostics.clear(); occurrences.clear();
        y = 0; gap = 0; breakBefore = false; contentKey = "error";
        try {
            if (document.hasErrors()) {
                var errors = new ArrayList<Span>();
                for (Diagnostic diagnostic : document.diagnostics()) {
                    errors.add(Span.plain(document.source() + ":" + diagnostic.line() + ": " + diagnostic.message() + " "));
                }
                text(new HandbookDocument.Text(1, Kind.WARNING, errors, "", ""));
            } else {
                for (int index = 0; index < document.blocks().size(); index++) {
                    Block block = document.blocks().get(index);
                    if (block instanceof PageBreak) { if (!elements.isEmpty()) breakBefore = true; continue; }
                    String key = block instanceof HandbookDocument.Text text
                        ? text.kind() + ":" + text.spans() + ":" + text.prefix()
                        : ((Image) block).texture() + ":" + ((Image) block).caption();
                    String hash = Integer.toHexString(key.hashCode());
                    contentKey = hash + ":" + occurrences.merge(hash, 1, Integer::sum);
                    if (breakBefore) { nextPage(); breakBefore = false; }
                    if (block instanceof HandbookDocument.Text text) {
                        if (text.kind() == Kind.HEADING) keepHeading(document.blocks(), index);
                        text(text);
                    } else if (block instanceof Image image) picture(image);
                }
            }
            if (!elements.isEmpty() || pages.isEmpty()) pages.add(new Page(elements));
        } catch (IllegalArgumentException exception) {
            diagnostics.add(exception.getMessage());
            // Fail the whole article layout rather than show a deceptively incomplete article.
            pages.clear(); elements = new ArrayList<>(); y = 0; gap = 0;
            List<Line> error = wrap(List.of(Span.plain("Layout error: " + exception.getMessage())), WIDTH, metrics);
            for (Line line : error.stream().limit(BODY_HEIGHT / step).toList()) place(0, line, anchor(1, 0));
            pages.add(new Page(elements));
        }
        List<Line> title = wrap(List.of(Span.plain(document.title())), (int) (WIDTH / 1.25F), metrics);
        if (title.size() > 2) {
            diagnostics.add("Title exceeds two lines; full title is available on hover");
            Line last = title.get(1);
            String value = last.plain();
            while (!value.isEmpty() && metrics.width(value + "…", false, false) > WIDTH / 1.25F) {
                value = value.substring(0, value.offsetByCodePoints(value.length(), -1));
            }
            title = List.of(title.getFirst(), wrap(List.of(Span.plain(value + "…")), (int) (WIDTH / 1.25F), metrics).getFirst());
        }
        return new HandbookLayout(pages, title, diagnostics);
    }

    private void text(HandbookDocument.Text text) {
        boolean heading = text.kind() == Kind.HEADING;
        List<Span> spans = heading ? text.spans().stream()
            .map(span -> new Span(span.text(), true, span.code(), span.link())).toList() : text.spans();
        boolean note = text.kind() == Kind.NOTE || text.kind() == Kind.WARNING;
        if (note) { note(text); return; }
        int indent = text.kind() == Kind.LIST_ITEM ? metrics.width(text.widestPrefix(), false, false) + 4 : 0;
        List<Line> lines = wrap(spans, WIDTH - indent, metrics);
        int before = heading ? 6 : 4;
        spacing(before);
        int cursor = 0;
        while (cursor < lines.size()) {
            int available = (BODY_HEIGHT - y) / step;
            if (available == 0 || available < 2 && lines.size() - cursor > 1 && !elements.isEmpty()) {
                nextPage(); continue;
            }
            int count = Math.min(available, lines.size() - cursor);
            if (lines.size() - cursor - count == 1 && count > 2) count--;
            if (text.kind() == Kind.LIST_ITEM) {
                Line prefix = wrap(List.of(Span.plain(cursor == 0 ? text.prefix() : "↳")), indent, metrics).getFirst();
                elements.add(new HandbookLayout.Text(0, BODY_TOP + y, prefix.width(), step, prefix, anchor(text.line(), cursor)));
            }
            for (int part = 0; part < count; part++) {
                place(indent, lines.get(cursor), anchor(text.line(), cursor)); cursor++;
            }
            if (cursor < lines.size()) nextPage();
        }
        gap = 4;
    }

    private void note(HandbookDocument.Text text) {
        List<Line> lines = wrap(text.spans(), WIDTH - 8, metrics);
        int overhead = 8 + step;
        int whole = overhead + lines.size() * step;
        spacing(4);
        if (whole <= BODY_HEIGHT && whole > BODY_HEIGHT - y && !elements.isEmpty()) nextPage();
        int cursor = 0;
        while (cursor < lines.size()) {
            int count = Math.min(lines.size() - cursor, (BODY_HEIGHT - y - overhead) / step);
            if (count <= 0) { nextPage(); continue; }
            int height = overhead + count * step;
            boolean warning = text.kind() == Kind.WARNING;
            elements.add(new Box(0, BODY_TOP + y, WIDTH, height, warning, anchor(text.line(), cursor)));
            String label = metrics.noteLabel(warning, cursor > 0);
            List<Line> labels = wrap(List.of(new Span(label, true, false, null)), WIDTH - 8, metrics);
            if (labels.size() > 1) throw new IllegalArgumentException("Note label is too wide");
            y += 4;
            place(4, labels.getFirst(), anchor(text.line(), cursor));
            for (int part = 0; part < count; part++) { place(4, lines.get(cursor), anchor(text.line(), cursor)); cursor++; }
            y += 4;
            if (cursor < lines.size()) nextPage();
        }
        gap = 4;
    }

    private void picture(Image image) {
        ImageInfo info = images.apply(image.texture());
        List<Line> caption = wrap(List.of(Span.plain(image.caption())), WIDTH, metrics);
        int captionHeight = caption.isEmpty() ? 0 : 3 + caption.size() * step;
        int maximumHeight = Math.min(image.maxHeight(), BODY_HEIGHT - captionHeight);
        if (maximumHeight < 1) throw new IllegalArgumentException("Line " + image.line() + ": image caption exceeds one page");
        double scale = Math.min(image.width() / (double) info.width(), maximumHeight / (double) info.height());
        int width = Math.max(1, (int) Math.floor(info.width() * scale));
        int height = Math.max(1, (int) Math.floor(info.height() * scale));
        spacing(4);
        if (height + captionHeight > BODY_HEIGHT - y && !elements.isEmpty()) nextPage();
        elements.add(new Picture((WIDTH - width) / 2, BODY_TOP + y, width, height,
            image.texture(), image.caption(), info, anchor(image.line(), 0)));
        if (info.missing()) diagnostics.add("Line " + image.line() + ": missing/invalid PNG " + image.texture());
        y += height;
        if (!caption.isEmpty()) y += 3;
        for (int index = 0; index < caption.size(); index++) place(0, caption.get(index), anchor(image.line(), index + 1));
        gap = 4;
    }

    private void keepHeading(List<Block> blocks, int index) {
        int needed = 0;
        for (int next = index; next < blocks.size(); next++) {
            Block block = blocks.get(next);
            if (block instanceof HandbookDocument.Text text && text.kind() == Kind.HEADING) {
                List<Span> bold = text.spans().stream().map(span -> new Span(span.text(), true, span.code(), span.link())).toList();
                needed += wrap(bold, WIDTH, metrics).size() * step + (next == index ? 6 : 4);
            } else {
                if (block instanceof Image image) {
                    ImageInfo info = images.apply(image.texture());
                    int captions = wrap(List.of(Span.plain(image.caption())), WIDTH, metrics).size();
                    int maximum = Math.min(image.maxHeight(), BODY_HEIGHT - (captions == 0 ? 0 : 3 + captions * step));
                    needed += Math.max(1, (int) Math.floor(Math.min(image.width() / (double) info.width(),
                        maximum / (double) info.height()) * info.height())) + (captions == 0 ? 0 : 3 + captions * step);
                } else if (block instanceof HandbookDocument.Text text) {
                    needed += Math.min(2, wrap(text.spans(), WIDTH - (text.kind() == Kind.PARAGRAPH ? 0 : 12), metrics).size()) * step;
                }
                break;
            }
        }
        if (needed <= BODY_HEIGHT && needed > BODY_HEIGHT - y && !elements.isEmpty()) nextPage();
    }

    private void spacing(int desired) {
        if (!elements.isEmpty()) y += Math.max(gap, desired);
        if (y >= BODY_HEIGHT && !elements.isEmpty()) nextPage();
        gap = 0;
    }

    private void place(int x, Line line, Anchor anchor) {
        elements.add(new HandbookLayout.Text(x, BODY_TOP + y, line.width(), step, line, anchor));
        y += step;
    }

    private Anchor anchor(int line, int fragment) { return new Anchor(line, fragment, contentKey); }

    private void nextPage() {
        if (elements.isEmpty()) { y = 0; gap = 0; return; }
        if (pages.size() >= MAX_PAGES - 1) throw new IllegalArgumentException("Article exceeds 256 pages");
        pages.add(new Page(elements)); elements = new ArrayList<>(); y = 0; gap = 0;
    }
}
