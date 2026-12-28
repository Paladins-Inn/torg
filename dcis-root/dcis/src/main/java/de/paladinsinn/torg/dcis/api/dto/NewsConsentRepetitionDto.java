/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

/**
 * The planned repetition of the events of all consents to the naming of operatives (ADR-041).
 *
 * @param operatives the number of operatives with a consent.
 * @author klenkes74
 * @since 4.2.0
 */
public record NewsConsentRepetitionDto(int operatives) {
}
