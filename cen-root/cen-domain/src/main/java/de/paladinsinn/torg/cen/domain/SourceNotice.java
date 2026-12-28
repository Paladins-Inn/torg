/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

/**
 * The notices of an article for its editor after a change of its source object (ADR-065).
 */
public enum SourceNotice {
    /** The source object changed after an editor changed the article. */
    SOURCE_CHANGED,
    /** The source object was deleted in the DCIS. */
    SOURCE_DELETED,
    /**
     * The DCIS removed the data of a person from the source object: the operative is pseudonymised (ADR-041). The
     * editor checks every text for the former name and description.
     */
    SOURCE_PSEUDONYMIZED,
    /**
     * The handler of an operative no longer consents to its naming (ADR-041). The article is about the operative or
     * links to it, and it cannot be released without a consent.
     */
    SOURCE_CONSENT_ENDED
}
