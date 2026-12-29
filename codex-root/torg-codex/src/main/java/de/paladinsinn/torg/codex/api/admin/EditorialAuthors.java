/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.admin;

import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * The authors of the changes of a catalog entry, as far as the editor sees their user profiles (ADR-053, ADR-064, ADR-066):
 * the author of a change is personal data. Without user profiles, no author shows.
 */
@Component
@RequiredArgsConstructor
public class EditorialAuthors {
    private final ObjectProvider<UserProfileQuery> profiles;
    private final ObjectProvider<SecurityCallerFactory> callers;

    /**
     * Finds the author of a change.
     *
     * @param actor          the user profile that acted, or {@code null}
     * @param authentication the editor
     * @return the profile; empty for a job, an unknown profile, and a profile that the editor may not see
     */
    public Optional<UserProfile> find(UUID actor, Authentication authentication) {
        UserProfileQuery query = profiles.getIfAvailable();
        SecurityCallerFactory factory = callers.getIfAvailable();
        if (actor == null || query == null || factory == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(query.get(actor, factory.from(authentication)));
        } catch (ProfileNotFoundException hidden) {
            return Optional.empty();
        }
    }
}
