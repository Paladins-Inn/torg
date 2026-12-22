/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;

/**
 * The tile of the related object beside a form or the facts of a detail page ({@code fragments/relatedTile.jte}): the
 * mission of a briefing or the note to operatives that a report answers. The pages pass it as the model attribute
 * {@code related}; the fragment endpoints answer it alone when the choice of the form changes.
 *
 * @param t       the localizer.
 * @param mission the mission tile; {@code null} if there is none or the reader may not see it.
 * @param note    the note tile; {@code null} if there is none or the reader may not see it.
 */
public record RelatedTileView(MessageLocalizer t, MissionTileView mission, NoteTile note) {
    /** The model attribute of the related tile. */
    public static final String ATTRIBUTE = "related";

    /**
     * @return {@code true} if there is no tile to show.
     */
    public boolean empty() {
        return mission == null && note == null;
    }
}
