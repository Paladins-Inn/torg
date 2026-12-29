/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.UUID;

/**
 * An event of the history of a user profile in the REST API (ADR-064).
 *
 * @param id      the id.
 * @param type    the type in lower case with hyphens, for example {@code roles-changed}.
 * @param data    the details; never secrets.
 * @param creator    the id of the profile that caused the event; absent for the system or for a reader who may not
 *                   see it.
 * @param created    when it happened, UTC.
 * @param visibility who reads it: {@code public}, {@code private}, or {@code secret} (ADR-053).
 * @param hasChanges whether the change log knows what the action changed (ADR-066): the sub-resource {@code changes} of the
 *                   entry then answers.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserProfileHistoryEntryDto(UUID id, String type, String data, UUID creator, String created,
                                         String visibility, boolean hasChanges) {
    /**
     * An entry without visibility.
     *
     * @param id      the id.
     * @param type    the type in lower case with hyphens.
     * @param data    the details.
     * @param creator the id of the profile that caused the event; absent for the system.
     * @param created when it happened, UTC.
     */
    public UserProfileHistoryEntryDto(final UUID id, final String type, final String data, final UUID creator,
                                      final String created) {
        this(id, type, data, creator, created, null, false);
    }
}
