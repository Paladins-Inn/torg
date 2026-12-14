/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * An operative in the list.
 *
 * @param url         the detail page.
 * @param name        the name.
 * @param portraitSrc the portrait source, {@code null} for none.
 * @param clearance   the clearance, e.g. "α - Alpha".
 * @param cosm        the cosm display name.
 * @param occupation  the occupation, {@code null} for none.
 * @param retired     whether the operative is retired.
 */
public record Tile(
        String url,
        String name,
        String portraitSrc,
        String clearance,
        String cosm,
        String occupation,
        boolean retired
) {
}
