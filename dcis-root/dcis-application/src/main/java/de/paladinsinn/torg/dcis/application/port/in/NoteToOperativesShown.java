/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.time.OffsetDateTime;
import java.util.Set;

/**
 * What the form of a note to operatives showed when the user opened it. A change of a note that got another publish date
 * meanwhile is refused, and a faction that somebody else removed does not come back.
 *
 * @param publishDate the publish date that the form showed; {@code null} if it sent none.
 * @param factions    the slugs of the factions that the form showed as assigned.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public record NoteToOperativesShown(OffsetDateTime publishDate, Set<String> factions) {
}
