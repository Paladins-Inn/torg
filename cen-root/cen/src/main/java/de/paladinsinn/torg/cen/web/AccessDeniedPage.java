/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

/**
 * The model of the template {@code cen/pages/accessDenied.jte}: the answer to a request that the user may not make
 * (ADR-065).
 *
 * @param frame      the page frame.
 * @param profileUrl the own profile; {@code null} for a user without one.
 */
public record AccessDeniedPage(CenFrame frame, String profileUrl) {
}
