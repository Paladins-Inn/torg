/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The common fields of the data of a DCIS event (event catalogue, ADR-003, ADR-065). The data is the full state of
 * the object after the change; a {@code deleted} event carries the field {@code deleted}.
 *
 * <p>The event classes of CEN declare only the fields that a news text may use. Jackson ignores every other field of
 * the data, so internal notes, success criteria, teams, commanders, locations, and similar fields are never read.</p>
 */
@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public abstract class DcisObjectEvent {
    /** The id of the object; also {@code ce-subject}. */
    private UUID id;
    /** The version of the object for optimistic locking. */
    private int version;
    /** The time of creation. */
    private OffsetDateTime created;
    /** The time of the last change, or {@code null}. */
    private OffsetDateTime modified;
    /** The time of deletion, or {@code null}. */
    private OffsetDateTime deleted;
}
