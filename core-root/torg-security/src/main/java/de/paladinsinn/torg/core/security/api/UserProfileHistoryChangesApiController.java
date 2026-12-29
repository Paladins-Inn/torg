/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * The values before and after the action of a history entry of a user profile (ADR-053, ADR-066), a sub-resource of the
 * entry; the use case leaves out what the caller may not see.
 */
@RestController
@RequestMapping(path = "${torg.security.api.base-path:" + UserProfileApiController.DEFAULT_BASE_PATH + "}",
        produces = {UserProfileApiController.MEDIA_TYPE, MediaType.APPLICATION_JSON_VALUE})
@RequiredArgsConstructor
public class UserProfileHistoryChangesApiController {
    private final ProfileHistoryChangeQuery query;
    private final ProfileAccess access;
    private final UserProfileApiMapper mapper;
    private final SecurityCallerFactory callers;

    /**
     * @param id             the id of the profile.
     * @param entry          the id of the history entry.
     * @param authentication a caller who reads the history.
     * @return the changes that the caller may see.
     */
    @GetMapping(UserProfileApiController.BY_ID + "/history/{entry}/changes")
    public ProfileChangesDto changes(@PathVariable final UUID id, @PathVariable final UUID entry,
                                     final Authentication authentication) {
        SecurityCaller caller = callers.from(authentication);
        if (caller.isAnonymous() && !access.publicProfiles()) {
            throw new UserProfileApiController.UnauthenticatedException();
        }
        return mapper.toChanges(query.changes(id, entry, caller));
    }
}
