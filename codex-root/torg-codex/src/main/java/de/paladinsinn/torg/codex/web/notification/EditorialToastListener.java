/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.in.EditorialEntrySaved;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import de.paladinsinn.torg.core.application.message.ActionToasts;
import de.paladinsinn.torg.core.application.message.ToastTexts;
import de.paladinsinn.torg.core.security.security.CurrentProfile;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Turns the domain events of the editorial catalog into toasts for the editor who saved (ADR-024): the one place that
 * maps the kind of the change to a fixed code. The texts are English like the rest of the Torg Codex UI (ADR-044).
 */
@Component
@RequiredArgsConstructor
public class EditorialToastListener implements ToastTexts {
    /** The code of a new entry. */
    static final String CREATED = "editorial-entry-created";
    /** The code of a changed entry. */
    static final String SAVED = "editorial-entry-saved";
    private static final Map<String, String> TEXTS = Map.of(CREATED, "The entry is created.",
            SAVED, "The entry is saved.");

    private final ApplicationEventPublisher publisher;

    /**
     * @param event a domain event of the catalog; its toast appears after the commit.
     */
    @EventListener
    public void on(final DomainEvent<?> event) {
        if (event.payload() instanceof EditorialEntrySaved saved && CurrentProfile.is(saved.editor())) {
            ActionToasts.publish(publisher::publishEvent, () -> Optional.of(saved.created() ? CREATED : SAVED));
        }
    }

    @Override
    public Optional<String> text(final String code, final List<String> arguments, final Locale locale) {
        return Optional.ofNullable(TEXTS.get(code));
    }
}
