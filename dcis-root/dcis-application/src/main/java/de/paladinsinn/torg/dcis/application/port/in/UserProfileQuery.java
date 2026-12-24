/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: reading user profiles (ADR-056). The rules of {@link UserProfileVisibility} decide which profiles a
 * caller sees; the adapters hide the fields that the caller may not see.
 */
public interface UserProfileQuery {
    /**
     * The profile as owner of the entries it writes. Nobody controls it here: writing an entry needs no controller.
     *
     * @param profile the profile.
     * @return the profile as owner of a new history entry.
     */
    static HistoryOwner historyOwner(final UserProfile profile) {
        return new HistoryOwner(HistoryOwnerType.USER_PROFILE, profile.getId(), null);
    }

    /**
     * The profile as owner of its history for a reader (ADR-053, ADR-056). The owner of the profile controls it and
     * sees its {@code private} entries. The history service decides control by the id of the user profile of the
     * reader; the controller is set only after the immutable identity (issuer and subject) of the reader matched the
     * profile as well. For every other reader nobody controls the profile.
     *
     * @param profile the profile.
     * @param reader  the reader of the history, or the writer of a manual entry.
     * @return the profile as owner of its history.
     */
    static HistoryOwner historyOwner(final UserProfile profile, final OperativeCaller reader) {
        return new HistoryOwner(HistoryOwnerType.USER_PROFILE, profile.getId(),
                UserProfileVisibility.owns(reader, profile) ? profile.getId() : null);
    }

    /**
     * @param id     the id of the profile.
     * @param caller the reader.
     * @return the profile.
     * @throws UserProfileNotFoundException   if the profile does not exist or the caller may not see it; a hidden
     *                                        profile answers like a missing one.
     */
    UserProfile get(UUID id, OperativeCaller caller);

    /**
     * @param caller the signed-in user.
     * @return the own profile of the caller, deactivated or not; empty for anonymous callers and for users who never
     *         signed in to the UI.
     */
    Optional<UserProfile> findOwn(OperativeCaller caller);

    /**
     * Pages the profiles the caller may see, ordered by name: anonymous callers see the active, publicly visible
     * profiles, signed-in users their own active profile in addition, and {@code JUDGE} and {@code ADMIN} every active
     * profile.
     *
     * @param filter  the role and whether deactivated profiles are listed too.
     * @param request the requested page.
     * @param caller  the reader.
     * @return a page of the profiles.
     * @throws OperativeAccessDeniedException if the filter asks for deactivated profiles and the caller is neither
     *                                        {@code JUDGE} nor {@code ADMIN}.
     */
    Page<UserProfile> list(UserProfileFilter filter, PageRequest request, OperativeCaller caller);

    /**
     * @param id     the id of the profile.
     * @param caller the reader; must manage the profile.
     * @return the blocked profiles, ordered by name; a profile the caller may not see carries its id only.
     * @throws UserProfileNotFoundException   if the profile does not exist or the caller may not see it.
     * @throws OperativeAccessDeniedException if the caller sees but does not manage the profile.
     */
    List<BlacklistEntry> blacklisted(UUID id, OperativeCaller caller);

    /**
     * The profiles that the editor of a profile may put on its blacklist: the active profiles the caller sees, without
     * the profile itself, plus the profiles already on the blacklist.
     *
     * @param id     the id of the edited profile.
     * @param caller the editor; must manage the profile.
     * @return the candidates, ordered by name; a blocked profile the caller may not see carries its id only.
     * @throws UserProfileNotFoundException   if the profile does not exist or the caller may not see it.
     * @throws OperativeAccessDeniedException if the caller sees but does not manage the profile.
     */
    List<BlacklistEntry> blacklistCandidates(UUID id, OperativeCaller caller);

    /**
     * Finds the active arbitrations of the profile that a profile of the given set presides over (ADR-060). The page
     * of the changed blacklist uses it to tell the user that the judge keeps the case.
     *
     * @param id      the id of the user profile that is a party of the arbitrations.
     * @param blocked the ids of the profiles that were put on its blacklist.
     * @param caller  the caller.
     * @return the ids of the arbitrations; empty if none.
     * @throws UserProfileNotFoundException if the profile does not exist or the caller may not see it.
     */
    List<UUID> arbitrationsKeepingJudge(UUID id, Collection<UUID> blocked, OperativeCaller caller);
}
