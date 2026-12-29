/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.UserProfile;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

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
     * @param caller a caller who sees the profile ({@link ProfileAccess#sees}).
     * @return the profile.
     * @throws ProfileNotFoundException if the profile does not exist or the caller may not see it.
     */
    UserProfile get(UUID id, SecurityCaller caller);

    /**
     * Reads the choice for the additional filter and sort key of the application from a request (ADR-064).
     *
     * @param parameters gives the value of a request parameter, or {@code null}.
     * @param caller     the caller.
     * @return the choice for {@link UserProfileFilter#choice()}; {@link ProfileListChoice#NONE} without a key or a choice.
     */
    ProfileListChoice listChoice(UnaryOperator<String> parameters, SecurityCaller caller);

    /**
     * Lists the profiles. If the text of the filter is a complete id and the caller finds profiles by their id
     * ({@link ProfileAccess#searchesById}), the list holds exactly this profile, whatever its state and visibility and
     * whatever else the filter says; it is empty if no profile has the id. For every other caller, the id is a normal
     * search text, so the answer never tells whether a profile has it.
     *
     * @param filter  the filter.
     * @param request the requested page.
     * @param caller  an admin or a manager (every filter), a role of the profile list (active profiles), or, with
     *                public profiles, anybody (active, publicly visible profiles and the own profile).
     * @return a page of the matching profiles, ordered by name or by the additional key of the application.
     * @throws ProfileAccessDeniedException if the caller may not list profiles, or asks for locked or closed profiles
     *                                      that only an admin or a manager lists in the list of public profiles.
     */
    Page<UserProfile> list(UserProfileFilter filter, PageRequest request, SecurityCaller caller);

    /**
     * @param id      the id of the profile.
     * @param request the requested page.
     * @param caller  a caller who reads the history ({@link ProfileAccess#readsHistory}).
     * @return a page of the entries of the history that the caller reads, the newest first.
     * @throws ProfileNotFoundException if the profile does not exist or the caller may not read its history.
     */
    default Page<ProfileHistoryEvent> history(final UUID id, final PageRequest request, final SecurityCaller caller) {
        return history(id, null, request, caller);
    }

    /**
     * Reads the history with the visibility rules of ADR-053: the caller reads the entries of the visibilities of
     * {@link ProfileAccess#visibleHistory} and the {@code private} entries it created; the creator of an entry is
     * removed for a caller who may not see it ({@link ProfileAccess#seesCreator}).
     *
     * @param id         the id of the profile.
     * @param visibility only entries of this visibility; {@code null} for all.
     * @param request    the requested page.
     * @param caller     a caller who reads the history ({@link ProfileAccess#readsHistory}).
     * @return a page of the entries of the history that the caller reads, the newest first.
     * @throws ProfileNotFoundException if the profile does not exist or the caller may not read its history.
     */
    Page<ProfileHistoryEvent> history(UUID id, HistoryVisibility visibility, PageRequest request,
                                      SecurityCaller caller);

    /**
     * @param id     the id of the profile.
     * @param caller the caller.
     * @return the visibilities of the manual entries that the caller adds to the history of the profile, for the
     *         controls of a form; empty if the caller adds none or may not read the history.
     */
    Set<HistoryVisibility> manualHistoryVisibilities(UUID id, SecurityCaller caller);

    /**
     * @param id     the id of the profile.
     * @param caller the owner, an admin, or a manager.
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
