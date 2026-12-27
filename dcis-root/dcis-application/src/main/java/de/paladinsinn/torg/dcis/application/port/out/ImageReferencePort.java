/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import java.util.UUID;

/**
 * Driven port: which data objects use an image url (ADR-042). A replaced title image is deleted only if no data object
 * uses it anymore, so a change of one object never deletes the portrait of an operative or the title image of another
 * object.
 */
public interface ImageReferencePort {
    /**
     * @param url the image url, for example {@code /images/<uuid>}.
     * @return {@code true} if an operative (portrait), a mission, a report, or a note to operatives (title image), or a
     *         decision point (image, ADR-062) uses the url, deleted data objects included, because they may be
     *         restored.
     */
    boolean isReferenced(String url);

    /**
     * @param url       the image url, for example {@code /images/<uuid>}.
     * @param operative the id of the operative whose portrait does not count.
     * @return {@code true} if any other data object uses the url, as in {@link #isReferenced(String)}.
     */
    boolean isReferencedElsewhere(String url, UUID operative);
}
