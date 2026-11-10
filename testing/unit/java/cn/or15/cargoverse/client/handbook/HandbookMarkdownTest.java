package cn.or15.cargoverse.client.handbook;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.client.handbook.HandbookDocument.*;

class HandbookMarkdownTest {
    static HandbookDocument parse(String text) {
        return HandbookMarkdown.parse(ResourceLocation.parse("test:containers/guide"),
            ResourceLocation.parse("test:handbook/entries/zh_cn/containers/guide.md"), HandbookCategory.CONTAINERS, text);
    }

    @Test void parsesHeaderAndAllSupportedBlocksWithSourceLines() {
        var document = parse("""
            ---
            order: 12
            icon: minecraft:chest
            ---
            # 货柜说明
            中文一行
            中文下一行

            ## 小节
            普通 **重点** 与 `cargo_id`，[相关](entry:test:containers/other)。

            9. 第一项
            1. 第二项

            ![示意](test:textures/handbook/test.png){width=48 max_height=32}

            > [!WARNING]
            > 无法撤销。

            <!-- pagebreak -->
            继续阅读。
            """);
        assertFalse(document.hasErrors(), document.diagnostics().toString());
        assertEquals("货柜说明", document.title());
        assertEquals(12, document.order());
        assertEquals(ResourceLocation.parse("minecraft:chest"), document.icon());
        var paragraph = (Text) document.blocks().getFirst();
        assertEquals(6, paragraph.line());
        assertEquals("中文一行中文下一行", HandbookMarkdown.plain(paragraph.spans()));
        var styled = (Text) document.blocks().get(2);
        assertTrue(styled.spans().stream().anyMatch(Span::bold));
        assertTrue(styled.spans().stream().anyMatch(Span::code));
        assertTrue(styled.spans().stream().anyMatch(span -> span.link() != null));
        assertEquals("9.", ((Text) document.blocks().get(3)).prefix());
        assertEquals("10.", ((Text) document.blocks().get(4)).prefix());
        assertEquals("10.", ((Text) document.blocks().get(3)).widestPrefix());
        var image = (Image) document.blocks().get(5);
        assertEquals(48, image.width()); assertEquals(32, image.maxHeight());
        assertEquals(Kind.WARNING, ((Text) document.blocks().get(6)).kind());
        assertInstanceOf(PageBreak.class, document.blocks().get(7));
    }

    @Test void joinsLatinWordsAndKeepsEscapedMarkupLiteral() {
        var document = parse("# Title\n\nhello\nworld\n\n\\# literal \\*stars\\* `**literal**` \\[label\\]");
        assertFalse(document.hasErrors());
        assertEquals("hello world", HandbookMarkdown.plain(((Text) document.blocks().getFirst()).spans()));
        assertEquals("# literal *stars* **literal** [label]", HandbookMarkdown.plain(((Text) document.blocks().get(1)).spans()));
        assertEquals("Hello. Next sentence", HandbookMarkdown.plain(((Text) parse("# T\nHello.\nNext sentence").blocks().getFirst()).spans()));
    }

    @Test void invalidStructuresAreReportedInsteadOfSilentlyDropped() {
        for (String source : List.of("", "# Empty", "## Missing title\ntext", "# One\n# Two\ntext",
            "---\norder: x\n---\n# T\ntext", "---\norder: 1\norder: 2\n---\n# T\ntext",
            "---\nunknown: 1\n---\n# T\ntext", "---\norder: 1", "# T\n#### Not supported",
            "# T\n  - Nested", "# T\n```code```", "# T\n> [!TIP]\n> Unknown", "# T\n> [!WARNING]",
            "# T\n![x](https://site/image.png)", "# T\n![x](test:textures/../secret.png)",
            "# T\n![x](C:/secret.png)", "# T\n![x](test:textures/a.gif)",
            "# T\n![x](test:textures/a.png){width=131}", "# T\n![x](test:textures/a.png){max_height=159}",
            "# T\n![x](test:textures/a.png){width=3 width=5}", "# T\n![x](test:textures/a.png){x=3}",
            "# T\n[external](https://site)", "# T\n[relative](../file)", "# T\n<script>no</script>")) {
            assertTrue(parse(source).hasErrors(), source);
        }
    }

    @Test void boundsInputAndTerminatesOnManyLists() {
        assertTrue(parse("# T\n" + "x".repeat(HandbookMarkdown.MAX_BYTES)).hasErrors());
        assertTimeout(Duration.ofSeconds(3), () -> {
            var document = parse("# T\n" + "- x\n".repeat(3000));
            assertTrue(document.hasErrors());
            assertTrue(document.blocks().size() <= HandbookMarkdown.MAX_BLOCKS);
        });
    }

    @Test void commentAndLineEndingsDoNotCreateContent() {
        var document = parse("\uFEFF# 标题\r\n<!-- 作者备注 -->\r\n\r\n内容\r\n");
        assertFalse(document.hasErrors()); assertEquals(1, document.blocks().size());
    }

    @Test void malformedBracketAndImageRunsHaveBoundedParsingCost() {
        assertTimeout(Duration.ofSeconds(2), () -> {
            parse("# T\n" + "[".repeat(60_000));
            parse("# T\n" + "[".repeat(60_000) + "](unclosed");
            assertTrue(parse("# T\n![" + "\\\\".repeat(30_000)).hasErrors());
        });
    }

    @Test void errorReportsAndImageCountsAreBounded() {
        var errors = parse("# T\n" + "#### unsupported\n".repeat(3000));
        assertTrue(errors.hasErrors());
        assertTrue(errors.diagnostics().size() <= HandbookMarkdown.MAX_DIAGNOSTICS);
        var images = parse("# T\n" + "![x](test:textures/a.png)\n".repeat(65));
        assertTrue(images.hasErrors());
        assertTrue(images.diagnostics().stream().anyMatch(diagnostic -> diagnostic.message().contains("64 images")));
    }
}
