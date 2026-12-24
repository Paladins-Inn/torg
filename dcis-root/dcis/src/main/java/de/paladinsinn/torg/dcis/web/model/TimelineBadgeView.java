/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * A small badge of an entry of the timeline (ADR-062): one logo for one faction or for several factions that share
 * it, or the name of a faction without a logo.
 *
 * @param logoUrl the URL of the logo; {@code null} for a text badge.
 * @param label   the localised text alternative (alt and title) that names all factions of the badge, or the name of
 *                the faction of a text badge.
 */
public record TimelineBadgeView(String logoUrl, String label) {
}
