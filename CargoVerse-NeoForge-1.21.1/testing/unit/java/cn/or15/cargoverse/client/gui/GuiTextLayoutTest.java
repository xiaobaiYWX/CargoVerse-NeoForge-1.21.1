package cn.or15.cargoverse.client.gui;

import net.minecraft.client.StringSplitter;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuiTextLayoutTest {
    private static final int LINE_HEIGHT = 9;
    private static final StringSplitter FONT = new StringSplitter((codePoint, style) -> 5);

    @Test
    void shortTextKeepsItsDesignScaleAndLongerTextShrinksToOneLine() {
        var shortText = fit("航运档案", 40, 11, 1.0F, 0.5F);
        assertEquals(1.0F, shortText.scale());
        assertEquals(List.of("航运档案"), visible(shortText));

        var longText = fit("Shipping Profile", 40, 11, 1.0F, 0.5F);
        assertEquals(0.5F, longText.scale());
        assertEquals(List.of("Shipping Profile"), visible(longText));
        assertEquals(40, longText.width(FONT));
        assertEquals(5, longText.height(LINE_HEIGHT));
        assertCentered(shortText, 11);
        assertCentered(longText, 11);
        assertFits(longText, 40, 11);
    }

    @Test
    void wrapsWithoutEllipsisWhenTheFullTranslationCanFitInTwoLines() {
        var layout = fit("Shipping License", 25, 11, 1.0F, 0.5F);
        assertEquals(List.of("Shipping", "License"), visible(layout));
        assertCentered(layout, 11);
        assertFits(layout, 25, 11);
    }

    @Test
    void putsEllipsisOnTheLastLineWhenTheAreaRunsOut() {
        var layout = fit("Ein sehr langer übersetzter Titel", 25, 11, 1.0F, 0.5F);
        assertEquals(2, layout.lines().size());
        assertTrue(visible(layout).getLast().endsWith("…"));
        assertTrue(layout.truncated());
        assertFits(layout, 25, 11);
    }

    @Test
    void respectsSingleLineHeightAndExplicitLineBreaks() {
        var single = fit("Registration Date", 25, 5, 1.0F, 0.5F);
        assertEquals(List.of("Registrat…"), visible(single));
        assertFits(single, 25, 5);

        var multiline = fit("A\nB", 25, 11, 1.0F, 0.5F);
        assertEquals(List.of("A", "B"), visible(multiline));
        assertFits(multiline, 25, 11);
    }

    @Test
    void wrappedDatapackDescriptionKeepsTheCharactersOnEitherSideOfEachBreak() {
        String description = "Vulcan来自露天工地的采购清单。天穹联合工业为它保留了围护与防雨结构，"
            + "工务部门则把那些被雨水浸坏的旧货单留作设计评审的附件。它在工厂与施工港之间往返，"
            + "装过的项目名称常比承运人的航海日志还多。";
        var glyphs = new StringSplitter((codePoint, style) -> codePoint < 128 ? 6 : 9);
        var layout = GuiTextLayout.fitWrapped(glyphs, LINE_HEIGHT, FormattedText.of(description),
            178, 60, 0.65F, 0.32F);
        assertFalse(layout.truncated());
        assertTrue(layout.lines().size() > 1);
        assertEquals(description, String.join("", visible(layout)));
        assertTrue(layout.lines().stream().allMatch(line -> glyphs.stringWidth(line) * layout.scale() <= 178));
    }

    @Test
    void wrappedRegistrationNoticeMeasuresBoldTextAndPreservesParagraphBreaks() {
        var glyphs = new StringSplitter((codePoint, style) -> style.isBold() ? 7 : 6);
        var notice = FormattedText.of("CargoVerse wishes you successful transportation.\n\n"
            + "If transportation fails, file an accident report.", Style.EMPTY.withBold(true));
        var layout = GuiTextLayout.fitWrapped(glyphs, LINE_HEIGHT, notice, 146, 68, 0.62F, 0.32F);

        assertFalse(layout.truncated());
        assertEquals(List.of("CargoVerse wishes you successful", "transportation.", "",
            "If transportation fails, file an", "accident report."), visible(layout));
        assertTrue(layout.lines().stream().allMatch(line -> glyphs.stringWidth(line) * layout.scale() <= 146));
    }

    @Test
    void wrappedTextShrinksToKeepAllLinesInsideAShortViewport() {
        String description = "货柜描述".repeat(15);
        var layout = GuiTextLayout.fitWrapped(FONT, LINE_HEIGHT, FormattedText.of(description),
            40, 20, 0.65F, 0.32F);

        assertTrue(layout.scale() < 0.65F);
        assertFalse(layout.truncated());
        assertEquals(description, String.join("", visible(layout)));
        assertFits(layout, 40, 20);
    }

    private static GuiTextLayout fit(String text, int width, int height, float preferredScale, float minimumScale) {
        return GuiTextLayout.fit(FONT, LINE_HEIGHT, FormattedText.of(text), width, height,
            preferredScale, minimumScale);
    }

    private static List<String> visible(GuiTextLayout layout) {
        return layout.lines().stream().map(FormattedText::getString).toList();
    }

    private static void assertFits(GuiTextLayout layout, int width, int height) {
        assertTrue(layout.lines().stream().allMatch(line -> FONT.stringWidth(line) * layout.scale() <= width));
        assertTrue(renderedHeight(layout) <= height);
    }

    private static void assertCentered(GuiTextLayout layout, int height) {
        assertEquals(height / 2.0F, layout.centeredY(LINE_HEIGHT, height) + renderedHeight(layout) / 2.0F, 0.0001F);
    }

    private static float renderedHeight(GuiTextLayout layout) {
        return (LINE_HEIGHT + (layout.lines().size() - 1) * (LINE_HEIGHT + 1)) * layout.scale();
    }
}
