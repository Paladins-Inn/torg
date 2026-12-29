/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.changelog;

import java.time.Instant;

/**
 * A changeset that Liquibase applied to the database.
 *
 * @param order     the position in the sequence of all changesets
 * @param executed  the time of the execution
 * @param changeset the id of the changeset
 * @param version   the label with the module and the version that ship it (ADR-047), or {@code null}
 * @param tag       the tag of the database after it, or {@code null}
 */
public record AppliedChangeset(int order, Instant executed, String changeset, String version, String tag) {
}
