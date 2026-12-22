/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * The title image of a mission, a report, or a note to operatives follows the portrait of an operative: when a change
 * replaces or removes the image, the uploaded image behind the old url is deleted from the shared image function
 * (ADR-042). The port deletes only own uploads of the owner and ignores external urls.
 *
 * @author klenkes74
 * @since 2.0.1
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class TitleImages {
    /**
     * Deletes the old image if the change replaced or removed it; an unchanged image stays.
     *
     * @param images the port of the stored images.
     * @param before the image url before the change; {@code null} if there was none.
     * @param after  the image url after the change; {@code null} if there is none.
     * @param owner  the id of the user profile on whose behalf the image is deleted; {@code null} deletes nothing.
     */
    static void dropReplaced(final OperativePortraitPort images, final String before, final String after,
                             final UUID owner) {
        if (before != null && !before.equals(after)) {
            images.delete(before, owner);
        }
    }
}
