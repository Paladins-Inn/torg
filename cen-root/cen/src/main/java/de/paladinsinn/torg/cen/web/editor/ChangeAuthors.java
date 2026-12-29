/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * The authors of the changes of an article, as far as the editor sees their user profiles (ADR-064, ADR-066): the author of
 * a change is personal data.
 */
@Component
@RequiredArgsConstructor
public class ChangeAuthors {
    private final UserProfileQuery profiles;
    private final SecurityCallerFactory callers;

    /**
     * @param actor          the user profile that acted, or {@code null}.
     * @param authentication the editor.
     * @return the name; {@code null} for an event, a job, and a profile that the editor may not see.
     */
    String name(final UUID actor, final Authentication authentication) {
        if (actor == null) {
            return null;
        }
        try {
            return profiles.get(actor, callers.from(authentication)).getName();
        } catch (ProfileNotFoundException hidden) {
            return null;
        }
    }
}
