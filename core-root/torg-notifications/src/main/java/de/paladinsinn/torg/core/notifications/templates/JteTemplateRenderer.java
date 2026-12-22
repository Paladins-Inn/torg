/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import com.vladsch.flexmark.util.ast.Node;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.notifications.api.BodyType;
import de.paladinsinn.torg.core.notifications.api.HeaderText;
import de.paladinsinn.torg.core.notifications.api.OutputFormat;
import de.paladinsinn.torg.core.notifications.api.RenderedBody;
import de.paladinsinn.torg.core.notifications.api.RenderedNotification;
import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import de.paladinsinn.torg.core.notifications.api.TemplateModel;
import de.paladinsinn.torg.core.notifications.api.TemplateRenderer;
import gg.jte.TemplateEngine;
import gg.jte.TemplateException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The adapter of {@link TemplateRenderer} with JTE as the only engine and Markdown as the shared source (T1, ADR-055).
 * <p>
 * A message template {@code <templateId>.jte} ({@code ContentType.Plain}) declares the parameter {@code model}, its
 * {@link TemplateModel} record, and MAY declare {@code t}, a {@link MessageLocalizer} with the locale of the
 * recipient. It writes Markdown that starts with a level-one heading, the subject. The pipeline renders the source
 * with {@link MarkdownEscapingOutput}, parses it once, and renders each output format from the same syntax tree.
 */
public final class JteTemplateRenderer implements TemplateRenderer {
    /** The longest subject. */
    public static final int SUBJECT_LENGTH = 200;
    private static final Pattern TEMPLATE_ID = Pattern.compile("[a-z0-9][a-z0-9_/-]*");

    private final TemplateEngine markdown;
    private final MessageLocalizer localizer;
    private final LinkPolicy links;
    private final MailHtmlRenderer mail;

    /**
     * @param markdown  the JTE engine of the message templates ({@code ContentType.Plain})
     * @param localizer the localizer of the resource bundles
     * @param links     the link policy
     * @param mail      the renderer of the HTML part
     */
    public JteTemplateRenderer(TemplateEngine markdown, MessageLocalizer localizer, LinkPolicy links,
                               MailHtmlRenderer mail) {
        this.markdown = markdown;
        this.localizer = localizer;
        this.links = links;
        this.mail = mail;
    }

    @Override
    public RenderedNotification render(String templateId, Locale locale, TemplateModel model, OutputFormat format,
                                       SenderProfile sender) {
        var texts = localizer.forLocale(locale);
        var source = new MarkdownEscapingOutput();
        try {
            markdown.render(templateName(templateId), Map.of("model", model, "t", texts), source);
        } catch (TemplateException failure) {
            throw new IllegalArgumentException("The message template " + templateId + " does not render", failure);
        }
        var message = MarkdownMessage.parse(source.toString(), links);
        var subject = HeaderText.clean(TextRenderer.PLAIN.inline(message.title()), SUBJECT_LENGTH);
        var all = children(message.document());
        var bodies = new ArrayList<RenderedBody>();
        if (format == OutputFormat.EMAIL) {
            bodies.add(new RenderedBody(BodyType.PLAIN_TEXT, String.join("\n\n", TextRenderer.PLAIN.blocks(all))));
            bodies.add(new RenderedBody(BodyType.HTML, mail.render(message, texts.locale(), subject, sender)));
        } else {
            DiscordParts.split(TextRenderer.DISCORD.blocks(all), DiscordParts.LIMIT)
                    .forEach(part -> bodies.add(new RenderedBody(BodyType.DISCORD_MARKDOWN, part)));
            bodies.add(new RenderedBody(BodyType.DISCORD_EMBED,
                    String.join("\n\n", TextRenderer.DISCORD.blocks(message.body()))));
        }
        return new RenderedNotification(format, texts.locale(), subject, bodies);
    }

    /** @return the name of the JTE template of the id */
    static String templateName(String templateId) {
        if (!TEMPLATE_ID.matcher(templateId).matches()) {
            throw new IllegalArgumentException("Invalid template id");
        }
        return templateId + ".jte";
    }

    private static List<Node> children(Node parent) {
        var children = new ArrayList<Node>();
        parent.getChildren().forEach(children::add);
        return children;
    }
}
