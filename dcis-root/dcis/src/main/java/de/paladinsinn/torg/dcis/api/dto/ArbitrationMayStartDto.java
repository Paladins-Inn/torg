/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

/**
 * Whether the caller may start an arbitration for a subject.
 *
 * @param allowed {@code true} if the subject exists and the caller is involved in it or holds the role {@code ORGA}.
 */
public record ArbitrationMayStartDto(boolean allowed) {
}
