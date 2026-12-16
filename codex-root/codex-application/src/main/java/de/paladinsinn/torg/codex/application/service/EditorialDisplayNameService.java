/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialDisplayNames;
import de.paladinsinn.torg.codex.application.port.out.EditorialActorPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.UUID;

/**
 * Own-or-chief rule of editor display names (FR-017, FR-018), shared by the admin browser and the admin API.
 *
 * <p>The caller's authority is checked before the proposal is examined, so a non-chief editor learns nothing about
 * another editor's name or existence. Valid names are stored through {@link EditorialIdentityPort}, whose store
 * enforces uniqueness; a duplicate is reported as a field diagnostic and leaves the stored name unchanged.
 */
@RequiredArgsConstructor
public final class EditorialDisplayNameService implements EditorialDisplayNames {
    private final EditorialActorPort actors;
    private final EditorialPermissionsPort permissions;
    private final EditorialIdentityPort identities;

    @Override
    public Editor current() {
        UUID self = self();
        return new Editor(self, identities.displayName(self).orElseThrow(EditorialDisplayNameService::denied), true);
    }

    @Override
    public List<Editor> editors() {
        UUID self = self();
        if (!permissions.chief()) {
            return List.of(current());
        }
        return identities.active().stream()
                .map(editor -> new Editor(editor.id(), editor.displayName(), editor.id().equals(self))).toList();
    }

    @Override
    public Editor rename(UUID editor, String displayName) {
        UUID self = self();
        if (!self.equals(editor) && !permissions.chief()) {
            throw denied();
        }
        String proposed = validated(displayName);
        try {
            if (!identities.rename(self, editor, proposed)) {
                throw EditorialCatalogException.notFound();
            }
        } catch (EditorialIdentityPort.DuplicateDisplayNameException taken) {
            throw issue("taken", "This display name is already used by another editor.");
        }
        return new Editor(editor, proposed, self.equals(editor));
    }

    private UUID self() {
        return actors.currentEditor().orElseThrow(EditorialDisplayNameService::denied);
    }

    private static String validated(String displayName) {
        String proposed = displayName == null ? "" : displayName.strip();
        if (proposed.isEmpty()) {
            throw issue("required", "Enter a display name.");
        }
        if (proposed.codePointCount(0, proposed.length()) > MAX_LENGTH) {
            throw issue("length", "Use at most " + MAX_LENGTH + " characters.");
        }
        if (proposed.codePoints().anyMatch(Character::isISOControl)) {
            throw issue("characters", "Do not use line breaks or other control characters.");
        }
        return proposed;
    }

    private static EditorialCatalogException issue(String code, String message) {
        return EditorialCatalogException.invalid(List.of(new EditorialCatalog.Issue(FIELD, code, message)));
    }

    private static EditorialCatalogException denied() {
        return EditorialCatalogException.denied("You may change only your own display name.");
    }
}
