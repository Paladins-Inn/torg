/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * The submitted fields of the faction form (ADR-043).
 *
 * @param slug         the slug; only used when creating, because the slug never changes.
 * @param name         the name.
 * @param description  the description.
 * @param cosm         the slug of the cosm; only used when creating, because the cosm never changes.
 * @param systemName   the system name shown in the UI while the faction is selected; blank for the default.
 * @param historyEntry the text of the history entry of the change; blank for the default text (ADR-053).
 * @param version      the version the edit form was opened with, carried back hidden and never shown (to-do 37);
 *                     blank when creating.
 */
public record FactionFormInput(String slug, String name, String description, String cosm, String systemName,
                               String historyEntry, String version) {
    /**
     * The fields without version, for example of the create form.
     *
     * @param slug         the slug.
     * @param name         the name.
     * @param description  the description.
     * @param cosm         the slug of the cosm.
     * @param systemName   the system name.
     * @param historyEntry the text of the history entry.
     */
    public FactionFormInput(final String slug, final String name, final String description, final String cosm,
                            final String systemName, final String historyEntry) {
        this(slug, name, description, cosm, systemName, historyEntry, null);
    }

    /**
     * @return the version the form was opened with; {@code null} if it is missing or malformed, so the use case
     *         compares the state it reads itself.
     */
    public Integer versionNumber() {
        try {
            return version == null || version.isBlank() ? null : Integer.valueOf(version.strip());
        } catch (NumberFormatException malformed) {
            return null;
        }
    }
}
