/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import java.util.List;

/**
 * A page of the revisions of an object, the newest first (ADR-066).
 *
 * @param content the revisions of the page.
 * @param total   the number of all revisions of the object.
 */
public record RevisionPage(List<ObjectRevision> content, long total) {
    /** Copies the list. */
    public RevisionPage {
        content = List.copyOf(content);
    }
}
