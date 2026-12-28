/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.message;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The texts of the codes of the toasts (ADR-024, ADR-044). Every module and application contributes the texts of its
 * own codes from its bundles.
 */
@FunctionalInterface
public interface ToastTexts {
    /**
     * @param code      the code of a toast.
     * @param arguments the arguments of the text.
     * @param locale    the language of the page.
     * @return the text; empty for a code of another module.
     */
    Optional<String> text(String code, List<String> arguments, Locale locale);
}
