/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.drafts;

import de.paladinsinn.torg.cen.application.port.out.DraftTemplates;
import de.paladinsinn.torg.cen.domain.ArticleLanguage;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceObject;
import org.springframework.context.MessageSource;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/**
 * Renders the drafts in {@code en} from the templates of the resource bundle {@code i18n/cen-drafts} (ADR-044,
 * ADR-065). The keys are {@code draft.&lt;area&gt;.title}, {@code draft.&lt;area&gt;.teaser}, and
 * {@code draft.&lt;area&gt;.text}; the
 * arguments are strings, so no number or date is formatted by the bundle:
 *
 * <ol start="0">
 *     <li>the name,</li>
 *     <li>the summary,</li>
 *     <li>the long text of a decision point,</li>
 *     <li>the real date of the happening ({@code yyyy-MM-dd}, UTC),</li>
 *     <li>the outcome of a report,</li>
 *     <li>the XP of an operative,</li>
 *     <li>the Core Earth Date (CED, {@code yyyy-MM-dd}).</li>
 * </ol>
 *
 * <p>A missing value is an empty text. The texts are cut to the longest allowed lengths.</p>
 */
public class MessageSourceDraftTemplates implements DraftTemplates {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE.withZone(ZoneOffset.UTC);

    private final MessageSource messages;

    /**
     * @param messages the bundle of the draft templates.
     */
    public MessageSourceDraftTemplates(final MessageSource messages) {
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    @Override
    public ArticleVariant render(final SourceObject source) {
        String prefix = "draft." + source.ref().kind().area() + ".";
        Object[] args = {
            text(source.name()), text(source.summary()), text(source.longText()),
            source.happened() == null ? "" : DATE.format(source.happened()), text(source.outcome()),
            source.xp() == null ? "" : source.xp().toString(),
            Objects.toString(source.ced(), "")
        };
        return ArticleVariant.fitted(ArticleLanguage.DEFAULT, message(prefix + "title", args),
                message(prefix + "teaser", args), message(prefix + "text", args));
    }

    private String message(final String key, final Object[] args) {
        return messages.getMessage(key, args, Locale.ENGLISH).strip();
    }

    private static String text(final String value) {
        return Objects.toString(value, "");
    }
}
