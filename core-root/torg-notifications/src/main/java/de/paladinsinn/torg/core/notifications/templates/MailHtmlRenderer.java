/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.util.data.MutableDataSet;
import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;

import java.util.Locale;

/**
 * Renders the HTML part of an email (step 4 of the template pipeline, ADR-055): the flexmark HTML renderer, the OWASP
 * sanitizer with the mail policy, and the JTE HTML frame. Raw HTML of a template is escaped, not rendered.
 */
public final class MailHtmlRenderer {
    /** The name of the HTML frame of the emails. */
    public static final String FRAME = "torg/notifications/mail-frame.jte";

    /**
     * The mail policy: the elements of Markdown, no scripts, no forms, no styles, no event attributes, no images, and
     * links only with {@code https} and {@code mailto}.
     */
    static final PolicyFactory POLICY = new HtmlPolicyBuilder()
            .allowElements("p", "h1", "h2", "h3", "h4", "h5", "h6", "ul", "ol", "li", "blockquote", "pre", "code",
                    "em", "strong", "hr", "br", "a", "table", "thead", "tbody", "tr", "th", "td")
            .allowUrlProtocols("https", "mailto")
            .allowAttributes("href").onElements("a")
            .allowAttributes("start").matching(java.util.regex.Pattern.compile("\\d{1,6}")).onElements("ol")
            .allowAttributes("align").matching(java.util.regex.Pattern.compile("left|center|right"))
            .onElements("th", "td")
            .requireRelsOnLinks("noopener", "noreferrer")
            .toFactory();

    private static final HtmlRenderer HTML = HtmlRenderer.builder(new MutableDataSet(MarkdownMessage.OPTIONS)
            .set(HtmlRenderer.ESCAPE_HTML, true)
            .set(HtmlRenderer.PERCENT_ENCODE_URLS, true)).build();

    private final TemplateEngine frames;

    /** @param frames the JTE engine with the precompiled HTML frame ({@code ContentType.Html}) */
    public MailHtmlRenderer(TemplateEngine frames) {
        this.frames = frames;
    }

    /** @return the sanitised message in the HTML frame */
    public String render(MarkdownMessage message, Locale locale, String subject, SenderProfile sender) {
        var body = POLICY.sanitize(HTML.render(message.document()));
        var output = new StringOutput();
        frames.render(FRAME, new MailFrame(locale.toLanguageTag(), MailFrame.direction(locale), subject,
                sender.displayName(), sender.accentColour(), sender.footer(), body), output);
        return output.toString();
    }
}
