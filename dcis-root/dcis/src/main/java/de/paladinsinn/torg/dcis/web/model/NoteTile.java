/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * A note to operatives as tile: the list of the notes and the tile at the right edge of a report.
 *
 * @param url       the detail page.
 * @param name      the name of the note.
 * @param factions  the translated names of the assigned factions.
 * @param published the formatted publish date.
 * @param validity  the formatted start and end of the validity.
 * @param deleted   whether the note is deleted.
 */
public record NoteTile(
        String url,
        String name,
        List<String> factions,
        String published,
        String validity,
        boolean deleted
) {
}
