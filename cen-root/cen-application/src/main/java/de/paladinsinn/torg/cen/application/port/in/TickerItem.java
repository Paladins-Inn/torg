/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.SourceKind;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * An item of the news ticker (ADR-065): the name of a note to operatives, mission, or decision point that the DCIS
 * shows publicly and whose article of the faction is still a draft. It carries nothing else of the source object.
 *
 * @param kind     the kind of the source object.
 * @param sourceId the DCIS id of the source object.
 * @param name     the name.
 * @param ced      the Core Earth Date (CED) of the happening, or {@code null}; it orders the ticker.
 * @param happened the real time of the happening, or {@code null}.
 */
public record TickerItem(SourceKind kind, UUID sourceId, String name, LocalDate ced, Instant happened) {
}
