package cn.or15.cargoverse.client.handbook;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.client.handbook.HandbookLayout.*;

class HandbookPaginatorTest {
    static final HandbookTextLayout.Metrics FONT = new HandbookTextLayout.Metrics() {
        @Override public int width(String text, boolean bold, boolean code) {
            return text.codePointCount(0, text.length()) * (bold ? 7 : 6);
        }
        @Override public int lineHeight() { return 9; }
    };

    static HandbookLayout layout(String text) {
        return new HandbookPaginator(FONT, ignored -> new ImageInfo(200, 100, false)).layout(HandbookMarkdownTest.parse(text));
    }

    static List<Element> all(HandbookLayout result) {
        return result.pages().stream().flatMap(page -> page.elements().stream()).toList();
    }

    @Test void automaticFlowNeverOverrunsOrLosesLongText() {
        String body = "货物运输测试".repeat(400);
        var result = layout("# 说明\n\n" + body);
        assertTrue(result.pages().size() > 2);
        assertEquals(body, all(result).stream().filter(Text.class::isInstance).map(Text.class::cast)
            .map(text -> text.line().plain()).reduce("", String::concat));
        assertWithinPage(result);
    }

    @Test void explicitBreaksDoNotCreateLeadingTrailingOrConsecutiveBlankPages() {
        var result = layout("# T\n<!-- pagebreak -->\nA\n\n<!-- pagebreak -->\n<!-- pagebreak -->\nB\n\n<!-- pagebreak -->");
        assertEquals(2, result.pages().size());
        assertEquals("A", ((Text) result.pages().getFirst().elements().getFirst()).line().plain());
        assertEquals("B", ((Text) result.pages().getLast().elements().getFirst()).line().plain());
    }

    @Test void imageAndWholeCaptionMoveTogetherAndPreserveAspectRatio() {
        var result = layout("# T\n\n" + "x".repeat(210) + "\n\n![图注](test:textures/test.png)");
        var images = all(result).stream().filter(Picture.class::isInstance).map(Picture.class::cast).toList();
        assertEquals(1, images.size());
        var picture = images.getFirst();
        assertEquals(picture.width() / 2, picture.height());
        var imagePage = result.pages().stream().filter(page -> page.elements().contains(picture)).findFirst().orElseThrow();
        assertTrue(imagePage.elements().stream().filter(Text.class::isInstance).map(Text.class::cast)
            .anyMatch(text -> text.line().plain().equals("图注")));
        assertWithinPage(result);
    }

    @Test void longWarningsAreSplitWithAFrameAndLabelOnEveryPage() {
        var result = layout("# T\n\n> [!WARNING]\n> " + "库存不可恢复".repeat(100));
        assertTrue(result.pages().size() > 1);
        for (Page page : result.pages()) assertInstanceOf(Box.class, page.elements().getFirst());
        assertTrue(all(result).stream().filter(Text.class::isInstance).map(Text.class::cast)
            .anyMatch(text -> text.line().plain().contains("cont.")));
        assertWithinPage(result);
    }

    @Test void listContinuationKeepsIndentAndDoesNotRepeatTheNumber() {
        var result = layout("# T\n\n9. " + "内容".repeat(160) + "\n1. 第二项");
        assertTrue(result.pages().size() > 1);
        assertEquals(1, all(result).stream().filter(Text.class::isInstance).map(Text.class::cast)
            .filter(text -> text.line().plain().equals("9.")).count());
        assertEquals(1, all(result).stream().filter(Text.class::isInstance).map(Text.class::cast)
            .filter(text -> text.line().plain().equals("10.")).count());
        assertWithinPage(result);
    }

    @Test void headingDoesNotBecomeAnOrphanAtTheBottom() {
        var result = layout("# T\n" + "文".repeat(252) + "\n\n## Next\n\n两行".repeat(8));
        for (Page page : result.pages()) {
            var text = page.elements().stream().filter(Text.class::isInstance).map(Text.class::cast).toList();
            if (!text.isEmpty()) assertNotEquals("Next", text.getLast().line().plain());
        }
        assertWithinPage(result);
    }

    @Test void missingImagesHaveAPlaceholderAndOversizeCaptionsFailVisibly() {
        var document = HandbookMarkdownTest.parse("# T\n![图注](test:textures/missing.png)");
        var missing = new HandbookPaginator(FONT, ignored -> ImageInfo.MISSING).layout(document);
        assertTrue(all(missing).stream().anyMatch(element -> element instanceof Picture picture && picture.info().missing()));
        assertFalse(missing.diagnostics().isEmpty());
        var invalid = layout("# T\n![" + "很长的图注".repeat(100) + "](test:textures/image.png)");
        assertEquals(1, invalid.pages().size());
        assertFalse(invalid.diagnostics().isEmpty());
        assertTrue(all(invalid).stream().anyMatch(element -> element instanceof Text text && text.line().plain().contains("Layout error")));
    }

    @Test void boundedPagesAndBadFontsNeverCauseInfinitePagination() {
        assertTimeout(Duration.ofSeconds(3), () -> {
            var blocks = new ArrayList<HandbookDocument.Block>();
            for (int i = 0; i < 300; i++) {
                blocks.add(new HandbookDocument.PageBreak(i * 2 + 1));
                blocks.add(new HandbookDocument.Text(i * 2 + 2, HandbookDocument.Kind.PARAGRAPH,
                    List.of(HandbookDocument.Span.plain("Page")), "", ""));
            }
            var doc = HandbookMarkdownTest.parse("# T\nText");
            var result = new HandbookPaginator(FONT, ignored -> ImageInfo.MISSING).layout(new HandbookDocument(
                doc.id(), doc.source(), doc.category(), doc.title(), doc.order(), doc.icon(), blocks, List.of()));
            assertFalse(result.diagnostics().isEmpty()); assertEquals(1, result.pages().size());
        });
        var hugeFont = new HandbookTextLayout.Metrics() {
            public int width(String text, boolean bold, boolean code) { return 6; }
            public int lineHeight() { return 100; }
        };
        assertThrows(IllegalArgumentException.class, () -> new HandbookPaginator(hugeFont, ignored -> ImageInfo.MISSING));
    }

    @Test void wrappingPreservesStylesLinksAndUnicodeClusters() {
        var link = net.minecraft.resources.ResourceLocation.parse("test:containers/other");
        var lines = HandbookTextLayout.wrap(List.of(new HandbookDocument.Span("A😀e\u0301中文", true, false, link)), 14, FONT);
        assertEquals("A😀e\u0301中文", lines.stream().map(HandbookTextLayout.Line::plain).reduce("", String::concat));
        assertTrue(lines.stream().flatMap(line -> line.runs().stream()).allMatch(run -> run.span().bold() && run.span().link().equals(link)));
        assertTrue(lines.stream().noneMatch(line -> line.plain().startsWith("\u0301")));
        assertTrue(lines.stream().allMatch(line -> line.width() <= 14));
    }

    @Test void pageAnchorFindsOriginalTextAfterRepagination() {
        var result = layout("# T\n" + "内容".repeat(300));
        for (int i = 0; i < result.pages().size(); i++) assertEquals(i, result.pageFor(result.pages().get(i).anchor(), 0));
    }

    @Test void contentAnchorSurvivesTextInsertedBeforeItsParagraph() {
        String target = "目标内容".repeat(70);
        var before = layout("# T\n\n前言\n\n" + target);
        var anchor = all(before).stream().filter(Text.class::isInstance).map(Text.class::cast)
            .filter(text -> text.line().plain().startsWith("目标")).findFirst().orElseThrow().anchor();
        var after = layout("# T\n\n" + "新增说明".repeat(100) + "\n\n前言\n\n" + target);
        int page = after.pageFor(anchor, 0);
        assertTrue(page > 0);
        assertTrue(after.pages().get(page).elements().stream()
            .anyMatch(element -> element.anchor().contentKey().equals(anchor.contentKey())));
    }

    @Test void linkAndImageHitsUseTheSameImmutableGeometryAsDrawing() {
        var result = layout("# T\n普通 [" + "链接内容很长需要换行的文字".repeat(3)
            + "](entry:test:containers/next) 结尾\n\n![图注](test:textures/a.png)");
        var target = net.minecraft.resources.ResourceLocation.parse("test:containers/next");
        int linkedRuns = 0;
        for (Page page : result.pages()) {
            for (Element element : page.elements()) {
                if (element instanceof Text text) {
                    int x = text.x();
                    for (var run : text.line().runs()) {
                        var hit = page.hit(x + 0.5, text.y() + 0.5);
                        assertNotNull(hit);
                        assertEquals(run.span().link(), hit.link());
                        if (target.equals(run.span().link())) linkedRuns++;
                        x += run.width();
                    }
                    assertNull(page.hit(text.x() + text.width(), text.y() + 0.5));
                } else if (element instanceof Picture picture) {
                    assertInstanceOf(Picture.class, page.hit(picture.x(), picture.y()).element());
                    assertNull(page.hit(picture.x() + picture.width(), picture.y()));
                }
            }
        }
        assertTrue(linkedRuns >= 2);
        assertNull(result.pages().getFirst().hit(0, BODY_TOP - 0.01));
    }

    @Test void hitWidthsUseWholeRunsRatherThanAccumulatedRoundedGlyphWidths() {
        var fractional = new HandbookTextLayout.Metrics() {
            public int width(String text, boolean bold, boolean code) { return (int) Math.ceil(text.length() * 5.5); }
            public int lineHeight() { return 9; }
        };
        var lines = HandbookTextLayout.wrap(List.of(HandbookDocument.Span.plain("ABC")), 30, fractional);
        assertEquals(17, lines.getFirst().width());
        assertEquals(17, lines.getFirst().runs().getFirst().width());
    }

    static void assertWithinPage(HandbookLayout result) {
        assertFalse(result.pages().isEmpty());
        for (Element element : all(result)) {
            assertTrue(element.x() >= 0 && element.y() >= BODY_TOP, element.toString());
            assertTrue(element.x() + element.width() <= WIDTH, element.toString());
            assertTrue(element.y() + element.height() <= BODY_TOP + BODY_HEIGHT, element.toString());
        }
    }
}
