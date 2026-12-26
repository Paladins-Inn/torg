/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.UserProfile;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: reading user profiles (ADR-064). {@link ProfileAccess} decides who sees what; the adapters hide the
 * fields the caller may not see.
 */
public interface UserProfileQuery {
    /**
     * @param caller the caller.
     * @return the own profile of the caller ("me"), locked or closed ones included; empty for anonymous callers and
     *         users without profile.
     */
    Optional<UserProfile> findOwn(SecurityCaller caller);

    /**
     * @param id     the id of the profile.
     * @param caller the owner or an admin.
     * @return the profile.
     * @throws ProfileNotFoundException if the profile does not exist or the caller may not see it.
     */
    UserProfile get(UUID id, SecurityCaller caller);

    /**
     * @param filter  the filter.
     * @param request the requested page.
     * @param caller  an admin.
     * @return a page of the matching profiles, ordered by name.
     * @throws ProfileAccessDeniedException if the caller is no admin.
     */
    Page<UserProfile> list(UserProfileFilter filter, PageRequest request, SecurityCaller caller);

    /**
     * @param id      the id of the profile.
     * @param request the requested page.
     * @param caller  the owner or an admin.
     * @return a page of the history of the profile, the newest event first.
     * @throws ProfileNotFoundException if the profile does not exist or the caller may not see it.
     */
    Page<ProfileHistoryEvent> history(UUID id, PageRequest request, SecurityCaller caller);

    /**
     * @param id     the id of the profile.
     * @param caller the owner or an admin.
     * @return the definitions of the profile extensions that the caller edits on the profile, in the configured
     *         order.
     * @throws ProfileNotFoundException if the profile does not exist or the caller may not see it in full.
     */
    List<ProfileAttributeDefinition> editableAttributes(UUID id, SecurityCaller caller);

    /**
     * @param profile a profile the caller sees.
     * @param caller  the reader.
     * @return the attributes of the profile that the caller sees; configured attributes only.
     */
    Map<String, String> visibleAttributes(UserProfile profile, SecurityCaller caller);
}
