/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Call only with issuer and subject from an already verified editorial credential. */
public interface EditorialIdentityPort {
    /**
     * Creates the local mapping when absent. A closed mapping stays empty until purged.
     *
     * <p>A new mapping gets a unique display name: the {@code preferred_username} when present, otherwise
     * {@code "<subject> (<issuer>)"}; a name already in use gets {@code " (<issuer>)"} appended. Existing
     * display names are never overwritten here, so later changes made in the admin interface persist.
     *
     * @param verifiedIssuer the verified token issuer
     * @param verifiedSubject the verified token subject
     * @param preferredUsername the verified {@code preferred_username} claim, or {@code null}
     * @return the local editor UUID, or empty for a closed account
     */
    Optional<UUID> resolveActive(String verifiedIssuer, String verifiedSubject, String preferredUsername);

    /**
     * Returns the display name of a local editor.
     *
     * @param editor the local editor UUID
     * @return the display name, or empty when the editor is unknown
     */
    Optional<String> displayName(UUID editor);

    /**
     * A local editor identity with its display name.
     * @param id local editor UUID
     * @param displayName unique display name
     */
    record Editor(UUID id, String displayName) {
    }

    /**
     * Returns the active (not closed) editors.
     *
     * @return the editors sorted by display name and UUID
     */
    List<Editor> active();

    /**
     * Changes the display name of an active editor and records a metadata-only audit entry (actor, target, time and
     * action, never the name) in the same transaction. Uniqueness is enforced by the store.
     *
     * @param actor the local UUID of the editor making the change
     * @param editor the local UUID of the renamed editor
     * @param displayName the new, already validated display name
     * @return {@code false} when the editor is unknown or closed; nothing was changed
     * @throws DuplicateDisplayNameException when another editor already uses the name; nothing was changed
     */
    boolean rename(UUID actor, UUID editor, String displayName);

    /** The display name is already used by another editor; nothing was changed. */
    final class DuplicateDisplayNameException extends RuntimeException {
        // Explicit constructor: it only passes a fixed message to super(...) without a stack trace; Lombok has no feature for that.
        public DuplicateDisplayNameException() {
            super("Display name already in use", null, false, false);
        }
    }
}
