/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.image.web.FramedImage;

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
 * @param image     the title image as the browser loads it; {@code null} if the note has none.
 * @param ced       the Core Earth Date (CED) in the language of the reader, or {@code null} (ADR-062).
 */
public record NoteTile(
        String url,
        String name,
        List<String> factions,
        String published,
        String validity,
        boolean deleted,
        FramedImage image,
        String ced
) {
    /** @return the address of the image as the browser loads it; {@code null} without an image. */
    public String imageSrc() {
        return image == null ? null : image.src();
    }
}
