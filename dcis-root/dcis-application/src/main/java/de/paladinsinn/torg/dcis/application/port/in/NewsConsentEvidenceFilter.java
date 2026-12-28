/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * The search for evidences of consents (ADR-041).
 *
 * @param operative the id of the operative; {@code null} for every operative.
 * @param profile   the id of the user profile that consented; {@code null} for every profile.
 * @author klenkes74
 * @since 4.2.0
 */
public record NewsConsentEvidenceFilter(UUID operative, UUID profile) {
}
