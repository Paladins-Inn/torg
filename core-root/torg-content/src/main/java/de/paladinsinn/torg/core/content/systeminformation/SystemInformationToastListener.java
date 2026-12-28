/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation;

import de.paladinsinn.torg.core.application.message.ActionToasts;
import de.paladinsinn.torg.core.application.message.ToastTexts;
import de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationTexts;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Turns the events of the system information into toasts (ADR-024, ADR-059), with the texts of the bundles
 * {@value SystemInformationTexts#BUNDLE}.
 */
@RequiredArgsConstructor
public class SystemInformationToastListener implements ToastTexts {
    /** The code of a saved message. */
    public static final String SAVED = "system-information.notice.saved";
    /** The code of a deleted message. */
    public static final String DELETED = "system-information.notice.deleted";
    /** The code of a change that another administrator made first; the page that detects it asks for the toast. */
    public static final String CONFLICT = "system-information.notice.conflict";
    private static final List<String> CODES = List.of(SAVED, DELETED, CONFLICT);

    private final ApplicationEventPublisher publisher;

    /**
     * @param event the saved message.
     */
    @EventListener
    public void on(final SystemInformationSaved event) {
        ActionToasts.publish(publisher::publishEvent, () -> Optional.of(SAVED));
    }

    /**
     * @param event the deleted message.
     */
    @EventListener
    public void on(final SystemInformationDeleted event) {
        ActionToasts.publish(publisher::publishEvent, () -> Optional.of(DELETED));
    }

    @Override
    public Optional<String> text(final String code, final List<String> arguments, final Locale locale) {
        return CODES.contains(code) ? Optional.of(SystemInformationTexts.forLocale(locale).apply(code))
                : Optional.empty();
    }
}
