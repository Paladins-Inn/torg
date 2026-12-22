/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.util.UUID;

/**
 * The debrief of one operative in a mission: how the operative performed. A debrief holds at most one entry per
 * operative, so two entries are equal when they name the same operative. The debrief that holds the entry is its
 * owner.
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "operative")
@ToString(of = {"operative", "success"})
public final class OperativeDebrief {
    /** The id of the operative. */
    private final UUID operative;
    /** A short description of the performance of the operative. */
    private final String description;
    /** The success level of the operative. */
    private final DebriefSuccess success;
}
