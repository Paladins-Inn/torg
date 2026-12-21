/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

/**
 * Driven port: the English texts of the history entries (ADR-053). The history service uses it for the default texts
 * of the entries and the display names of the data object types. History entries are written in English only, so the
 * texts never depend on the language of the request; the translated resource bundles are for the UI only (ADR-044).
 */
public interface HistoryTextPort {
    /**
     * @param key       the message key.
     * @param arguments the arguments of the message.
     * @return the text in English.
     */
    String text(String key, Object... arguments);
}
