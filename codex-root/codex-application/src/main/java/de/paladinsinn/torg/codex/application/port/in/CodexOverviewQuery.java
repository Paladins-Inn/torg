/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

/**
 * Driving port assembling the landing-page codex overview (FR-015).
 */
public interface CodexOverviewQuery {

    CodexHomeOverview loadOverview();
}
