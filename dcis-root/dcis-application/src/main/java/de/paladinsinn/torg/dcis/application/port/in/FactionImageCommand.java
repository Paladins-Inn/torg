/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Faction;

import java.util.List;
import java.util.UUID;

/**
 * Driving port: changing the images of a faction (ADR-042, ADR-043): logo, favicon, and symbol image. Only privileged
 * callers ({@code ORGA}, {@code ADMIN}) change them, like the other fields of a faction. An image is uploaded, attached
 * from an earlier upload, or given as https URL of another website; the server downloads such an image once and stores a
 * copy, so a visitor's browser never contacts the other website. All changes of one call write one history entry in the
 * transaction of the change (ADR-053).
 */
public interface FactionImageCommand {
    /**
     * @param id           the id of the faction.
     * @param changes      the changes, at most one per image; a later change of the same image replaces an earlier
     *                     one.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       the caller changing the faction.
     * @return the changed faction.
     * @throws OperativeAccessDeniedException if the caller is not privileged.
     * @throws FactionNotFoundException       if the faction does not exist or has been deleted.
     * @throws InvalidFactionException        if an image, an import URL, an alternative text, or the text of the
     *                                        history entry violates the rules.
     */
    Faction changeImages(UUID id, List<FactionImageChange> changes, String historyEntry, OperativeCaller caller);

    /**
     * Changes the images like {@link #changeImages(UUID, List, String, OperativeCaller)}.
     *
     * @param slug         the slug of the faction.
     * @param changes      the changes.
     * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
     * @param caller       the caller changing the faction.
     * @return the changed faction.
     * @throws OperativeAccessDeniedException if the caller is not privileged.
     * @throws FactionNotFoundException       if the faction does not exist or has been deleted.
     * @throws InvalidFactionException        if the changes violate the rules.
     */
    Faction changeImagesBySlug(String slug, List<FactionImageChange> changes, String historyEntry,
                               OperativeCaller caller);
}
