/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * A note to operatives as tile ({@code fragments/noteTile.jte}): the list of the notes, the tile beside the facts of
 * a report and the report form, and the bulletin board of the home page.
 *
 * @param url       the detail page.
 * @param name      the name of the note.
 * @param factions  the translated names of the assigned factions.
 * @param published the formatted publish date; {@code null} if the tile does not show it, like the teaser of the
 *                  bulletin board.
 * @param validity  the formatted start and end of the validity.
 * @param deleted   whether the note is deleted.
 * @param imageSrc  the title image as the browser loads it; {@code null} if the note has none.
 */
public record NoteTile(
        String url,
        String name,
        List<String> factions,
        String published,
        String validity,
        boolean deleted,
        String imageSrc
) {
}
