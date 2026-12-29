/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.in.CatalogRepeated;
import de.paladinsinn.torg.codex.application.port.in.EditorialEntryDeleted;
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
 * Turns the domain events of the editorial catalog into toasts for the editor who saved or deleted (ADR-024): the one place
 * that maps the kind of the change to a fixed code. The texts are English like the rest of the Torg Codex UI (ADR-044).
 */
@Component
@RequiredArgsConstructor
public class EditorialToastListener implements ToastTexts {
    /** The code of a new entry. */
    static final String CREATED = "editorial-entry-created";
    /** The code of a changed entry. */
    static final String SAVED = "editorial-entry-saved";
    /** The code of a deleted entry. */
    static final String DELETED = "editorial-entry-deleted";
    /** The code of the repeated events of all factions and cosms. */
    static final String REPEATED = "catalog-events-repeated";
    private static final Map<String, String> TEXTS = Map.of(CREATED, "The entry is created.",
            SAVED, "The entry is saved.", DELETED, "The entry is deleted.",
            REPEATED, "All factions and cosms are sent again.");

    private final ApplicationEventPublisher publisher;

    /**
     * @param event a domain event of the catalog; its toast appears after the commit.
     */
    @EventListener
    public void on(final DomainEvent<?> event) {
        if (event.payload() instanceof EditorialEntrySaved saved && CurrentProfile.is(saved.editor())) {
            ActionToasts.publish(publisher::publishEvent, () -> Optional.of(saved.created() ? CREATED : SAVED));
        } else if (event.payload() instanceof EditorialEntryDeleted deleted && CurrentProfile.is(deleted.editor())) {
            ActionToasts.publish(publisher::publishEvent, () -> Optional.of(DELETED));
        } else if (event.payload() instanceof CatalogRepeated repeated && CurrentProfile.is(repeated.caller())) {
            ActionToasts.publish(publisher::publishEvent, () -> Optional.of(REPEATED));
        }
    }

    @Override
    public Optional<String> text(final String code, final List<String> arguments, final Locale locale) {
        return Optional.ofNullable(TEXTS.get(code));
    }
}
