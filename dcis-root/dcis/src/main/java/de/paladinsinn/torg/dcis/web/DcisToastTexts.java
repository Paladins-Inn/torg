/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.message.ToastTexts;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The texts of the toasts of the DCIS (ADR-024, ADR-044): the keys {@code notice.} with the code.
 */
@Component
@RequiredArgsConstructor
public class DcisToastTexts implements ToastTexts {
    private final MessageLocalizer t;

    @Override
    public Optional<String> text(final String code, final List<String> arguments, final Locale locale) {
        String key = "notice." + code;
        MessageLocalizer texts = t.forLocale(locale);
        return key.equals(texts.lookup(key)) ? Optional.empty() : Optional.of(texts.text(key, arguments.toArray()));
    }
}
