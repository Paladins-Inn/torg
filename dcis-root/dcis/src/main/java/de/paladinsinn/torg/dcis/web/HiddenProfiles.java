/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import lombok.extern.slf4j.Slf4j;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * The pages answer a user profile that the viewer may not see like an unknown one (404), so they never reveal that it
 * exists. The use case rejects the read with {@link OperativeAccessDeniedException}; the pages turn that into
 * {@link UserProfileNotFoundException}. A change the viewer may not make stays 403.
 */
@Slf4j
final class HiddenProfiles {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private HiddenProfiles() {
    }

    /**
     * @param query  the profiles.
     * @param id     the id of the profile.
     * @param caller the viewer.
     * @return the profile.
     * @throws UserProfileNotFoundException if there is no profile of the id, or the viewer may not see it.
     */
    static UserProfile visible(final UserProfileQuery query, final UUID id, final OperativeCaller caller) {
        return visible(id, caller, () -> query.get(id, caller));
    }

    /**
     * @param id     the id of the profile that the read belongs to.
     * @param caller the viewer.
     * @param read   a read of the profile or of a part of it (for example the briefings of a commander).
     * @param <T>    the type of the result.
     * @return the result of the read.
     * @throws UserProfileNotFoundException if the read is denied: the viewer may not see the profile or the part.
     */
    static <T> T visible(final UUID id, final OperativeCaller caller, final Supplier<T> read) {
        try {
            return read.get();
        } catch (OperativeAccessDeniedException hidden) {
            log.info("User profile hidden from the caller: answered as not found. profile={}, caller={}",
                    id, caller.logId());
            throw new UserProfileNotFoundException(id);
        }
    }
}
