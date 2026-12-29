/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.domain.event.ArticleChanged;
import de.paladinsinn.torg.cen.domain.event.ArticleChanged.Change;
import de.paladinsinn.torg.cen.domain.event.ArticlesDeleted;
import de.paladinsinn.torg.core.application.message.ActionToasts;
import de.paladinsinn.torg.core.application.message.ToastTexts;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.application.message.UserToastRequested.Severity;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Turns the changes of the articles into toasts for the editor who made them (ADR-024, ADR-065): the one place that maps
 * the kind of a change to a fixed code. A code is the key of its text in the bundles. A toast appears after the commit,
 * and a request that made several changes shows all of them ({@code torg.messages.all-results}).
 */
@Component
@RequiredArgsConstructor
public class ArticleToastListener implements ToastTexts {
    private static final String PREFIX = "editor.message.";
    /** The code of a deletion that the editor cancelled; the controller asks for the toast, because nothing changed. */
    static final String KEPT = PREFIX + "variant-kept";
    /** The code of a form whose text is not stored; the controller, which knows the form, asks for the toast. */
    static final String UNSAVED = PREFIX + "unsaved";
    /** The code of deleted articles, with their number. */
    static final String DELETED = PREFIX + "articles-deleted";
    /** The code of articles that a deletion skipped, with their number; the controller, which knows them, asks for the toast. */
    static final String SKIPPED = PREFIX + "articles-skipped";
    /** The code of a deletion without a selected article; the controller asks for the toast, because nothing changed. */
    static final String NOTHING_SELECTED = PREFIX + "nothing-selected";
    private static final Map<Change, String> CODES = Map.of(
            Change.SAVED, PREFIX + "saved",
            Change.VARIANT_DELETED, PREFIX + "variant-deleted",
            Change.IMAGE_ADDED, PREFIX + "image-added",
            Change.IMAGE_REMOVED, PREFIX + "image-removed",
            Change.RELEASED, PREFIX + "released",
            Change.WITHDRAWN, PREFIX + "withdrawn",
            Change.NOTICE_ACKNOWLEDGED, PREFIX + "acknowledged");

    private final ApplicationEventPublisher publisher;
    private final MessageLocalizer texts;

    /**
     * @param event the change of an article.
     */
    @EventListener
    public void on(final ArticleChanged event) {
        ActionToasts.publish(publisher::publishEvent, () -> Optional.of(CODES.get(event.change())));
    }

    /**
     * @param event the deletion of articles; one toast for all of them.
     */
    @EventListener
    public void on(final ArticlesDeleted event) {
        publisher.publishEvent(UserToastRequested.of(Severity.SUCCESS, DELETED, event.count()));
    }

    @Override
    public Optional<String> text(final String code, final List<String> arguments, final Locale locale) {
        return code.startsWith(PREFIX) ? Optional.of(texts.forLocale(locale).text(code, arguments.toArray())) : Optional.empty();
    }
}
