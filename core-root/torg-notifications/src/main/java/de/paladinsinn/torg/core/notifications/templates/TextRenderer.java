/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import com.vladsch.flexmark.ast.AutoLink;
import com.vladsch.flexmark.ast.BlockQuote;
import com.vladsch.flexmark.ast.Code;
import com.vladsch.flexmark.ast.Emphasis;
import com.vladsch.flexmark.ast.FencedCodeBlock;
import com.vladsch.flexmark.ast.HardLineBreak;
import com.vladsch.flexmark.ast.Heading;
import com.vladsch.flexmark.ast.HtmlBlockBase;
import com.vladsch.flexmark.ast.IndentedCodeBlock;
import com.vladsch.flexmark.ast.Link;
import com.vladsch.flexmark.ast.ListBlock;
import com.vladsch.flexmark.ast.MailLink;
import com.vladsch.flexmark.ast.OrderedList;
import com.vladsch.flexmark.ast.Reference;
import com.vladsch.flexmark.ast.SoftLineBreak;
import com.vladsch.flexmark.ast.StrongEmphasis;
import com.vladsch.flexmark.ast.Text;
import com.vladsch.flexmark.ast.ThematicBreak;
import com.vladsch.flexmark.ext.tables.TableBlock;
import com.vladsch.flexmark.ext.tables.TableRow;
import com.vladsch.flexmark.ext.tables.TableSeparator;
import com.vladsch.flexmark.util.ast.Node;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Renders the syntax tree of a message as plain text or as Discord Markdown (step 4 of the template pipeline,
 * ADR-055). Plain text has no markup; links become {@code text (URL)}. Discord Markdown uses only what Discord
 * supports, escapes every ASCII punctuation character of the text, so no text forms a mention, a link, or formatting,
 * and turns tables into code blocks.
 */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public class TextRenderer {
    private static final int MAX_HASH_HEADING_LEVEL = 3;
    private static final int CAPACITY_MARGIN = 16;
    /** The plain-text renderer for emails. */
    public static final TextRenderer PLAIN = new TextRenderer(false);
    /** The Discord Markdown renderer. */
    public static final TextRenderer DISCORD = new TextRenderer(true);

    private final boolean discordFlavour;

    /** @return the rendered blocks in their order; empty blocks are left out */
    public List<String> blocks(List<Node> nodes) {
        var blocks = new ArrayList<String>();
        for (var node : nodes) {
            var text = block(node);
            if (!text.isBlank()) {
                blocks.add(text);
            }
        }
        return blocks;
    }

    /** @return the text of the inline content of the node */
    public String inline(Node parent) {
        var out = new StringBuilder();
        inline(parent, out);
        return out.toString();
    }

    private List<Node> children(Node parent) {
        var children = new ArrayList<Node>();
        parent.getChildren().forEach(children::add);
        return children;
    }

    private String block(Node node) {
        return switch (node) {
            case Heading heading -> heading(heading);
            case BlockQuote quote -> prefix(String.join("\n\n", blocks(children(quote))), "> ");
            case ListBlock list -> list(list);
            case FencedCodeBlock code -> code(code.getContentChars().toString());
            case IndentedCodeBlock code -> code(code.getContentChars().toString());
            case ThematicBreak ignored -> discordFlavour ? "───" : "----------";
            case TableBlock table -> table(table);
            case Reference ignored -> "";
            case HtmlBlockBase html -> text(html.getChars().unescape()).strip();
            default -> inline(node).strip();
        };
    }

    private String heading(Heading heading) {
        var text = inline(heading);
        if (discordFlavour) {
            return heading.getLevel() <= MAX_HASH_HEADING_LEVEL ? "#".repeat(heading.getLevel()) + " " + text : "**" + text + "**";
        }
        return text + "\n" + (heading.getLevel() == 1 ? "=" : "-").repeat(text.length());
    }

    private String list(ListBlock list) {
        var number = list instanceof OrderedList ordered ? ordered.getStartNumber() : 0;
        var items = new ArrayList<String>();
        for (var item : children(list)) {
            var marker = list instanceof OrderedList ? number++ + ". " : "- ";
            var content = String.join("\n", blocks(children(item)));
            items.add(marker + content.replace("\n", "\n" + " ".repeat(marker.length())));
        }
        return String.join("\n", items);
    }

    private String code(String content) {
        var text = content.endsWith("\n") ? content.substring(0, content.length() - 1) : content;
        if (discordFlavour) {
            return fence(text);
        }
        return prefix(text, "    ");
    }

    private String table(TableBlock table) {
        var rows = new ArrayList<List<String>>();
        table.getDescendants().forEach(node -> {
            if (node instanceof TableRow row && !(row.getParent() instanceof TableSeparator)) {
                var cells = new ArrayList<String>();
                row.getChildren().forEach(cell -> cells.add(PLAIN.inline(cell).strip()));
                rows.add(cells);
            }
        });
        var widths = new ArrayList<Integer>();
        for (var row : rows) {
            for (var i = 0; i < row.size(); i++) {
                if (widths.size() <= i) {
                    widths.add(0);
                }
                widths.set(i, Math.max(widths.get(i), row.get(i).length()));
            }
        }
        var lines = new ArrayList<String>();
        for (var row : rows) {
            var cells = new ArrayList<String>();
            for (var i = 0; i < row.size(); i++) {
                cells.add(row.get(i) + " ".repeat(widths.get(i) - row.get(i).length()));
            }
            lines.add(String.join(" | ", cells).stripTrailing());
        }
        var text = String.join("\n", lines);
        return discordFlavour ? fence(text) : text;
    }

    private static String prefix(String text, String prefix) {
        return prefix + text.replace("\n", "\n" + prefix);
    }

    private void inline(Node parent, StringBuilder out) {
        for (var child : children(parent)) {
            switch (child) {
                case Text text -> out.append(text(text.getChars().unescape()));
                case Code code -> {
                    // A backtick right before the span would lengthen its delimiter.
                    if (discordFlavour && !out.isEmpty() && out.charAt(out.length() - 1) == '`') {
                        out.append('\u200B');
                    }
                    out.append(code(code));
                }
                case Emphasis emphasis -> out.append(wrap("*", inline(emphasis)));
                case StrongEmphasis strong -> out.append(wrap("**", inline(strong)));
                case Link link -> out.append(link(inline(link), link.getUrl().unescape()));
                case AutoLink link -> out.append(discordFlavour ? "<" + url(link.getUrl().unescape()) + ">"
                        : link.getUrl().unescape());
                case MailLink mail -> out.append(text(mail.getText().unescape()));
                case SoftLineBreak ignored -> out.append(discordFlavour ? " " : "\n");
                case HardLineBreak ignored -> out.append('\n');
                default -> out.append(text(child.getChars().unescape()));
            }
        }
    }

    private String wrap(String marker, String text) {
        return discordFlavour ? marker + text + marker : text;
    }

    private String code(Code code) {
        var text = code.getText().toString();
        // CommonMark strips one space on both sides of a code span that has content besides spaces.
        if (text.length() > 2 && text.startsWith(" ") && text.endsWith(" ") && !text.isBlank()) {
            text = text.substring(1, text.length() - 1);
        }
        if (!discordFlavour) {
            return text;
        }
        // Double backticks with padding spaces: the neutralised content has no backtick run, so nothing ends the span
        // early, and DiscordParts can find the delimiters.
        return "`` " + neutralise(text) + " ``";
    }

    /** @return the code in a Discord code block whose fence the neutralised content cannot end */
    private static String fence(String code) {
        return "```\n" + neutralise(code) + "\n```";
    }

    /**
     * Neutralises code content for Discord, where it is not escaped: a zero-width space after every backtick, so no
     * backtick run can end a code span or block, and after every {@code @} and {@code <}, so no mention
     * ({@code @everyone}, {@code @here}, {@code <@id>}, {@code <@&id>}, {@code <#id>}) can form, even if a split puts
     * the content outside its code span.
     */
    static String neutralise(String code) {
        return code.replace("`", "`\u200B").replace("@", "@\u200B").replace("<", "<\u200B");
    }

    private String link(String text, String url) {
        if (url.toLowerCase(Locale.ROOT).startsWith("mailto:")) {
            return text;
        }
        if (discordFlavour) {
            return "[" + text + "](<" + url(url) + ">)";
        }
        return text.equals(url) ? url : text + " (" + url + ")";
    }

    /** @return the text, escaped for Discord */
    private String text(String text) {
        if (!discordFlavour) {
            return text;
        }
        var escaped = new StringBuilder(text.length() + CAPACITY_MARGIN);
        for (var i = 0; i < text.length(); i++) {
            var c = text.charAt(i);
            if (MarkdownEscapingOutput.isAsciiPunctuation(c)) {
                escaped.append('\\');
            }
            escaped.append(c);
        }
        return escaped.toString();
    }

    /**
     * @return the URL with parentheses percent-encoded; the link policy already rejects URLs with spaces and angle
     *         brackets, the other characters that could end a Discord link
     */
    private static String url(String url) {
        return url.replace("(", "%28").replace(")", "%29");
    }
}
