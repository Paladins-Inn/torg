/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import com.vladsch.flexmark.ast.AutoLink;
import com.vladsch.flexmark.ast.Heading;
import com.vladsch.flexmark.ast.Image;
import com.vladsch.flexmark.ast.ImageRef;
import com.vladsch.flexmark.ast.Link;
import com.vladsch.flexmark.ast.LinkRef;
import com.vladsch.flexmark.ast.Text;
import com.vladsch.flexmark.ext.tables.TablesExtension;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.parser.ParserEmulationProfile;
import com.vladsch.flexmark.util.ast.Document;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import com.vladsch.flexmark.util.sequence.BasedSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * The parsed Markdown of one message (step 3 of the template pipeline, ADR-055): parsed once with the CommonMark
 * profile and tables, cleaned by the {@link LinkPolicy}, and split into the subject and the body.
 * <p>
 * The first block MUST be a level-one heading; its text is the subject. Links that the policy does not allow become
 * their text; images become their alternative text, so an email never loads a remote image.
 */
public final class MarkdownMessage {
    /** The parser options shared by all renderers. */
    public static final DataHolder OPTIONS = new MutableDataSet()
            .setFrom(ParserEmulationProfile.COMMONMARK)
            .set(Parser.EXTENSIONS, List.of(TablesExtension.create()))
            .toImmutable();
    private static final Parser PARSER = Parser.builder(OPTIONS).build();

    private final Document document;
    private final Heading title;

    private MarkdownMessage(Document document, Heading title) {
        this.document = document;
        this.title = title;
    }

    /**
     * @param markdown the rendered Markdown source
     * @param links    the link policy
     * @return the parsed and cleaned message
     * @throws IllegalArgumentException if the first block is not a level-one heading
     */
    public static MarkdownMessage parse(String markdown, LinkPolicy links) {
        var document = PARSER.parse(markdown);
        if (!(document.getFirstChild() instanceof Heading heading) || heading.getLevel() != 1) {
            throw new IllegalArgumentException("A message template must start with a level-one heading");
        }
        clean(document, links);
        return new MarkdownMessage(document, heading);
    }

    private static void clean(Node node, LinkPolicy links) {
        var child = node.getFirstChild();
        while (child != null) {
            var next = child.getNext();
            // An if chain instead of a pattern switch with guards: the Checkstyle parser of the build cannot read the guards.
            if (child instanceof Link link && !links.allows(link.getUrl().unescape())) {
                next = unwrap(link, next);
            } else if (child instanceof LinkRef reference) {
                next = unwrap(reference, next);
            } else if (child instanceof AutoLink link && !links.allows(link.getUrl().unescape())) {
                replace(link, link.getText().unescape());
            } else if (child instanceof Image image) {
                replace(image, image.getText().unescape());
            } else if (child instanceof ImageRef image) {
                replace(image, image.getText().unescape());
            } else {
                clean(child, links);
            }
            child = next;
        }
    }

    /** Replaces the node by its children. @return the node to clean next: the first child, else {@code next} */
    private static Node unwrap(Node node, Node next) {
        var first = node.getFirstChild();
        var child = first;
        while (child != null) {
            var following = child.getNext();
            node.insertBefore(child);
            child = following;
        }
        node.unlink();
        return first != null ? first : next;
    }

    private static void replace(Node node, String text) {
        node.insertBefore(new Text(BasedSequence.of(MarkdownEscapingOutput.escape(text))));
        node.unlink();
    }

    /** @return the document with the subject heading */
    public Document document() {
        return document;
    }

    /** @return the subject heading */
    public Heading title() {
        return title;
    }

    /** @return the blocks after the subject heading */
    public List<Node> body() {
        var blocks = new ArrayList<Node>();
        for (var block = title.getNext(); block != null; block = block.getNext()) {
            blocks.add(block);
        }
        return blocks;
    }
}
