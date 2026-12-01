package cn.or15.cargoverse.client.handbook;

import net.minecraft.resources.ResourceLocation;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static cn.or15.cargoverse.client.handbook.HandbookDocument.*;

/** Deliberately restricted Markdown: no HTML, arbitrary files, URLs or executable directives. */
public final class HandbookMarkdown {
    public static final int MAX_BYTES = 128 * 1024;
    public static final int MAX_BLOCKS = 2048;
    public static final int MAX_IMAGES = 64;
    public static final int MAX_DIAGNOSTICS = 64;
    private static final Pattern HEADING = Pattern.compile("^(#{1,3}) (.+)$");
    private static final Pattern ITEM = Pattern.compile("^(?:- |([0-9]{1,6})\\. )(.+)$");
    private static final String ESCAPABLE = "\\*#[]()!>`{}";

    private final List<Diagnostic> diagnostics = new ArrayList<>();

    private HandbookMarkdown() { }

    public static HandbookDocument parse(ResourceLocation id, ResourceLocation source,
                                          HandbookCategory category, String markdown) {
        return new HandbookMarkdown().read(id, source, category, markdown);
    }

    private HandbookDocument read(ResourceLocation id, ResourceLocation source,
                                    HandbookCategory category, String markdown) {
        String title = id.getPath();
        int order = 1000;
        ResourceLocation icon = null;
        var blocks = new ArrayList<Block>();
        if (markdown.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            problem(1, "File exceeds 128 KiB");
            return new HandbookDocument(id, source, category, title, order, icon, blocks, diagnostics);
        }
        String[] lines = markdown.replace("\r\n", "\n").replace('\r', '\n').replaceFirst("^\\uFEFF", "").split("\n", -1);
        int cursor = 0;
        if (lines[0].equals("---")) {
            Set<String> keys = new HashSet<>();
            cursor++;
            while (cursor < lines.length && !lines[cursor].equals("---")) {
                int number = cursor + 1;
                String field = lines[cursor++];
                int colon = field.indexOf(':');
                if (colon <= 0) { problem(number, "Expected order: or icon: in file header"); continue; }
                String key = field.substring(0, colon).strip();
                String value = field.substring(colon + 1).strip();
                if (!keys.add(key)) problem(number, "Duplicate header key: " + key);
                try {
                    if (key.equals("order")) {
                        if (!value.matches("[0-9]{1,9}")) throw new IllegalArgumentException();
                        order = Integer.parseInt(value);
                    } else if (key.equals("icon")) {
                        icon = resource(value);
                    } else problem(number, "Unknown header key: " + key);
                } catch (IllegalArgumentException exception) { problem(number, "Invalid " + key + ": " + value); }
            }
            if (cursor == lines.length) problem(1, "Unclosed file header");
            else cursor++;
        }
        boolean foundTitle = false;
        int imageCount = 0;
        while (cursor < lines.length && blocks.size() < MAX_BLOCKS) {
            String line = lines[cursor];
            int number = cursor + 1;
            if (line.isBlank()) { cursor++; continue; }
            if (line.equals("<!-- pagebreak -->")) { blocks.add(new PageBreak(number)); cursor++; continue; }
            if (line.startsWith("<!--") && line.endsWith("-->") && line.indexOf("<!--", 4) < 0) { cursor++; continue; }
            Matcher heading = HEADING.matcher(line);
            if (heading.matches()) {
                int level = heading.group(1).length();
                if (level == 1) {
                    if (foundTitle || !blocks.isEmpty()) problem(number, "Exactly one # title must precede the body");
                    else { title = plain(inline(heading.group(2), number)); foundTitle = true; }
                } else {
                    blocks.add(new Text(number, Kind.HEADING, inline(heading.group(2), number), "", ""));
                }
                cursor++;
                continue;
            }
            if (line.startsWith("![")) {
                if (++imageCount > MAX_IMAGES) { problem(number, "Article exceeds 64 images"); break; }
                int width = 130, height = 96;
                try {
                    int bracket = closing(line, ']', 2);
                    if (bracket < 0 || bracket + 1 >= line.length() || line.charAt(bracket + 1) != '(') {
                        throw new IllegalArgumentException("Expected ![caption](resource)");
                    }
                    int end = closing(line, ')', bracket + 2);
                    if (end < 0) throw new IllegalArgumentException("Unclosed image target");
                    String parameters = line.substring(end + 1);
                    if (!parameters.isEmpty() && !(parameters.startsWith("{") && parameters.endsWith("}"))) {
                        throw new IllegalArgumentException("Unexpected content after image");
                    }
                    ResourceLocation texture = resource(line.substring(bracket + 2, end));
                    if (!texture.getPath().startsWith("textures/") || !texture.getPath().endsWith(".png")) {
                        throw new IllegalArgumentException("Images must name a textures/...png resource");
                    }
                    if (!parameters.isEmpty()) {
                        Set<String> keys = new HashSet<>();
                        for (String parameter : parameters.substring(1, parameters.length() - 1).strip().split("\\s+")) {
                            String[] pair = parameter.split("=", -1);
                            if (pair.length != 2 || !keys.add(pair[0]) || !pair[1].matches("[0-9]{1,3}")) {
                                throw new IllegalArgumentException("Invalid or duplicate image parameter: " + parameter);
                            }
                            int value = Integer.parseInt(pair[1]);
                            if (pair[0].equals("width") && value > 0 && value <= 130) width = value;
                            else if (pair[0].equals("max_height") && value > 0 && value <= 158) height = value;
                            else throw new IllegalArgumentException("Unknown or out-of-range image parameter: " + parameter);
                        }
                    }
                    blocks.add(new Image(number, texture, unescape(line.substring(2, bracket)), width, height));
                } catch (IllegalArgumentException exception) { problem(number, "Invalid image: " + exception.getMessage()); }
                cursor++;
                continue;
            }
            Matcher item = ITEM.matcher(line);
            if (item.matches()) {
                boolean ordered = item.group(1) != null;
                int nextNumber = ordered ? Integer.parseInt(item.group(1)) : 0;
                var items = new ArrayList<Text>();
                while (cursor < lines.length) {
                    if (lines[cursor].isBlank()) { cursor++; continue; }
                    Matcher next = ITEM.matcher(lines[cursor]);
                    if (!next.matches() || (next.group(1) != null) != ordered) break;
                    String prefix = ordered ? nextNumber++ + "." : "•";
                    items.add(new Text(cursor + 1, Kind.LIST_ITEM, inline(next.group(2), cursor + 1), prefix, ""));
                    if (items.size() + blocks.size() >= MAX_BLOCKS) break;
                    cursor++;
                }
                String widest = ordered ? nextNumber - 1 + "." : "•";
                for (Text entry : items) blocks.add(new Text(entry.line(), entry.kind(), entry.spans(), entry.prefix(), widest));
                continue;
            }
            if (line.startsWith("> ") || line.equals(">")) {
                Kind kind = Kind.NOTE;
                String first = line.length() == 1 ? "" : line.substring(2);
                boolean typed = first.startsWith("[!");
                if (typed && !first.equals("[!NOTE]") && !first.equals("[!WARNING]")) problem(number, "Unknown note type");
                if (!typed && isBlockSyntax(first)) problem(number, "Notes contain inline text only");
                if (first.equals("[!WARNING]")) kind = Kind.WARNING;
                StringBuilder text = new StringBuilder(typed ? "" : first);
                cursor++;
                while (cursor < lines.length && (lines[cursor].startsWith("> ") || lines[cursor].equals(">"))) {
                    String continuation = lines[cursor].length() == 1 ? "" : lines[cursor].substring(2);
                    if (isBlockSyntax(continuation)) problem(cursor + 1, "Notes contain inline text only");
                    join(text, continuation);
                    cursor++;
                }
                if (text.isEmpty()) problem(number, "Empty note");
                blocks.add(new Text(number, kind, inline(text.toString(), number), "", ""));
                continue;
            }
            if (isBlockSyntax(line) || line.startsWith(" ") || line.startsWith("\t")) {
                problem(number, "Unsupported or malformed block syntax"); cursor++; continue;
            }
            StringBuilder text = new StringBuilder(line);
            cursor++;
            while (cursor < lines.length && !lines[cursor].isBlank() && !isBlockSyntax(lines[cursor])) {
                if (lines[cursor].startsWith(" ") || lines[cursor].startsWith("\t")) break;
                join(text, lines[cursor++]);
            }
            blocks.add(new Text(number, Kind.PARAGRAPH, inline(text.toString(), number), "", ""));
        }
        if (cursor < lines.length && blocks.size() >= MAX_BLOCKS) problem(cursor + 1, "Article exceeds 2048 content blocks");
        if (!foundTitle) problem(1, "Missing initial # title");
        if (blocks.stream().noneMatch(block -> !(block instanceof PageBreak))) problem(1, "Article has no body");
        return new HandbookDocument(id, source, category, title, order, icon, blocks, diagnostics);
    }

    private static boolean isBlockSyntax(String line) {
        return line.startsWith("#") || line.startsWith("![") || line.startsWith(">")
            || line.startsWith("- ") || line.matches("[0-9]+\\..*") || line.startsWith("```")
            || line.startsWith("~~~") || line.startsWith("|") || line.startsWith("<") || line.equals("---");
    }

    private List<Span> inline(String text, int line) { return inline(text, line, null, false); }

    private List<Span> inline(String text, int line, ResourceLocation inheritedLink, boolean inheritedPonder) {
        var result = new ArrayList<Span>();
        var buffer = new StringBuilder();
        boolean bold = false;
        int bracketEnd = -2, parenFor = -1, parenEnd = -1;
        for (int index = 0; index < text.length();) {
            char ch = text.charAt(index);
            if (ch == '\\' && index + 1 < text.length() && ESCAPABLE.indexOf(text.charAt(index + 1)) >= 0) {
                buffer.append(text.charAt(index + 1)); index += 2; continue;
            }
            if (text.startsWith("**", index)) {
                flush(result, buffer, bold, false, inheritedLink, inheritedPonder);
                bold = !bold; index += 2; continue;
            }
            if (ch == '`') {
                int end = text.indexOf('`', index + 1);
                if (end >= 0) {
                    flush(result, buffer, bold, false, inheritedLink, inheritedPonder);
                    result.add(new Span(text.substring(index + 1, end), bold, true, inheritedLink, inheritedPonder));
                    index = end + 1; continue;
                }
            }
            if (ch == '[' && inheritedLink == null) {
                // Cache failed/forward scans: thousands of '[' must not create quadratic work.
                if (bracketEnd != -1 && bracketEnd < index) bracketEnd = closing(text, ']', index + 1);
                int close = bracketEnd;
                if (close >= 0 && close + 1 < text.length() && text.charAt(close + 1) == '(') {
                    if (parenFor != close) { parenFor = close; parenEnd = closing(text, ')', close + 2); }
                    int end = parenEnd;
                    if (end >= 0) {
                        String target = text.substring(close + 2, end);
                        try {
                            boolean ponder = target.startsWith("ponder:");
                            if (!ponder && !target.startsWith("entry:")) throw new IllegalArgumentException();
                            ResourceLocation link = resource(target.substring(ponder ? 7 : 6));
                            flush(result, buffer, bold, false, inheritedLink, inheritedPonder);
                            for (Span span : inline(text.substring(index + 1, close), line, link, ponder)) {
                                result.add(new Span(span.text(), bold || span.bold(), span.code(), link, ponder));
                            }
                        } catch (IllegalArgumentException exception) {
                            problem(line, "Links must name entry:namespace:category/article or ponder:namespace:item");
                            buffer.append(text, index, end + 1);
                        }
                        index = end + 1; continue;
                    }
                }
            }
            if (ch == '<' && (text.startsWith("<br", index) || text.startsWith("<script", index))) {
                problem(line, "HTML is not supported");
            }
            buffer.append(ch); index++;
        }
        flush(result, buffer, bold, false, inheritedLink, inheritedPonder);
        if (bold) diagnostic(line, false, "Unclosed ** emphasis");
        return List.copyOf(result);
    }

    private static int closing(String text, char token, int from) {
        for (int i = from; i < text.length(); i++) {
            if (text.charAt(i) == '\\') { i++; continue; }
            if (text.charAt(i) == token) return i;
        }
        return -1;
    }

    private static void flush(List<Span> result, StringBuilder text, boolean bold, boolean code, ResourceLocation link, boolean ponder) {
        if (!text.isEmpty()) { result.add(new Span(text.toString(), bold, code, link, ponder)); text.setLength(0); }
    }

    public static ResourceLocation resource(String value) {
        if (!value.contains(":") || value.contains("..") || value.contains("//") || value.contains("#")) {
            throw new IllegalArgumentException("Expected a namespace:path resource ID");
        }
        ResourceLocation location = ResourceLocation.tryParse(value);
        if (location == null || location.getPath().isEmpty() || location.getPath().startsWith("/")) throw new IllegalArgumentException("Invalid resource ID");
        return location;
    }

    private static String unescape(String text) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\\' && i + 1 < text.length() && ESCAPABLE.indexOf(text.charAt(i + 1)) >= 0) i++;
            result.append(text.charAt(i));
        }
        return result.toString();
    }

    public static String plain(List<Span> spans) {
        StringBuilder text = new StringBuilder();
        spans.forEach(span -> text.append(span.text()));
        return text.toString();
    }

    private static void join(StringBuilder target, String next) {
        if (!target.isEmpty() && !next.isEmpty()
            && !Character.isWhitespace(target.codePointBefore(target.length()))
            && Character.isLetterOrDigit(next.codePointAt(0))
            && "([{\"'".indexOf(target.charAt(target.length() - 1)) < 0
            && !isCjk(target.codePointBefore(target.length())) && !isCjk(next.codePointAt(0))) target.append(' ');
        target.append(next);
    }

    private static boolean isCjk(int codePoint) {
        var script = Character.UnicodeScript.of(codePoint);
        return script == Character.UnicodeScript.HAN || script == Character.UnicodeScript.HIRAGANA
            || script == Character.UnicodeScript.KATAKANA || script == Character.UnicodeScript.HANGUL;
    }

    private void problem(int line, String message) { diagnostic(line, true, message); }

    private void diagnostic(int line, boolean error, String message) {
        if (diagnostics.size() < MAX_DIAGNOSTICS) diagnostics.add(new Diagnostic(line, error, message));
        else diagnostics.set(MAX_DIAGNOSTICS - 1, new Diagnostic(line, true, "Too many diagnostics; article rejected"));
    }
}
