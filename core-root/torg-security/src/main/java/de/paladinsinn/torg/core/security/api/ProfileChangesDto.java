/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.UUID;

/**
 * What the action of a history entry changed in a user profile (ADR-053, ADR-066).
 *
 * @param entry         the id of the history entry.
 * @param created       whether the action created the profile.
 * @param previousKnown whether the values before the change are known.
 * @param changes       the changed fields that the caller may see.
 */
public record ProfileChangesDto(UUID entry, boolean created, boolean previousKnown, List<Change> changes) {
    /**
     * The change of one field.
     *
     * @param field  the name of the field.
     * @param before the value before; absent if the field was empty or the value is not known.
     * @param after  the value after; absent if the field is empty.
     * @param beforeHidden {@code true} if there may be a value before that the caller may not see; otherwise absent.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Change(String field, Object before, Object after, Boolean beforeHidden) {
    }
}
