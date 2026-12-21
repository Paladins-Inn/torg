/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

/**
 * Driven port: the texts of the resource bundles in the language of the current request (ADR-044). The history
 * service uses it for the default texts of the entries and the display names of the data object types (ADR-053).
 */
public interface HistoryTextPort {
    /**
     * @param key       the message key.
     * @param arguments the arguments of the message.
     * @return the text in the language of the current request.
     */
    String text(String key, Object... arguments);
}
