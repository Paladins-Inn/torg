/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

/**
 * The publication states of an article (ADR-065).
 */
public enum ArticleState {
    /** Created from an event and not yet changed by an editor. */
    DRAFT,
    /** An editor changed a variant or the images. */
    IN_EDIT,
    /** Released for publication: the article appears on the pages of its faction. */
    RELEASED,
    /** Taken back by an editor; no reader sees it. */
    WITHDRAWN
}
