/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The user profiles as REST resource (ADR-006, ADR-008, ADR-064) below {@code torg.security.api.base-path} (default
 * {@value #DEFAULT_BASE_PATH}): the list (admin, and the lean list of the roles of the profile list of the role
 * policy), the own profile, one profile, the change of the own data, the roles of the role policy, the lock of the
 * admin, the closing of an account, the retention hold of the admin, and the history. Every request needs a
 * signed-in caller (401 otherwise); the use cases decide every permission. The login creates the profiles, so no
 * request creates one; there is no request for the API keys. Thin controller: HTTP mapping only. The application
 * secures the path as well.
 */
@RestController
@RequestMapping(value = "${torg.security.api.base-path:" + UserProfileApiController.DEFAULT_BASE_PATH + "}",
        produces = {UserProfileApiController.MEDIA_TYPE, MediaType.APPLICATION_JSON_VALUE})
@RequiredArgsConstructor
public class UserProfileApiController {
    /** The default base path. */
    public static final String DEFAULT_BASE_PATH = "/api/user-profile";
    /** The versioned media type of the bodies (ADR-008, IANA PEN 33132). */
    public static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    /** The default page size. */
    public static final int DEFAULT_PAGE_SIZE = 20;
    private static final String BY_ID = "/{id:[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}}";

    private final UserProfileQuery query;
    private final UserProfileCommand command;
    private final AccountLifecycle lifecycle;
    private final ProfileAccess access;
    private final UserProfileApiMapper mapper;
    private final SecurityCallerFactory callers;

    /**
     * @param text           only profiles whose name or user name contains the text.
     * @param role           only profiles with this role.
     * @param includeLocked  whether locked profiles are listed too (admin only).
     * @param includeClosed  whether closed profiles are listed too (admin only).
     * @param page           the zero based page.
     * @param size           the page size, at most 100.
     * @param authentication the caller.
     * @return a page of the profiles, ordered by name.
     */
    @GetMapping
    @SuppressWarnings("java:S107") // a list handler takes its filter parameters
    public UserProfilePageDto list(
            @RequestParam(required = false) final String text,
            @RequestParam(required = false) final String role,
            @RequestParam(defaultValue = "false") final boolean includeLocked,
            @RequestParam(defaultValue = "false") final boolean includeClosed,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) final int size,
            final Authentication authentication) {
        SecurityCaller caller = signedIn(authentication);
        return mapper.toPage(query.list(new UserProfileFilter(role == null || role.isBlank() ? null : role, text,
                includeLocked, includeClosed), new PageRequest(page, size), caller));
    }

    /**
     * @param authentication the caller.
     * @return the own profile, locked or closed ones included.
     */
    @GetMapping("/me")
    public UserProfileDetailDto me(final Authentication authentication) {
        SecurityCaller caller = signedIn(authentication);
        return detail(query.findOwn(caller).orElseThrow(() -> new ProfileNotFoundException(null)), caller);
    }

    /**
     * @param id             the id of the profile.
     * @param authentication the caller.
     * @return the fields of the profile that the caller may see.
     */
    @GetMapping(BY_ID)
    public UserProfileDetailDto get(@PathVariable final UUID id, final Authentication authentication) {
        SecurityCaller caller = signedIn(authentication);
        return detail(query.get(id, caller), caller);
    }

    /**
     * @param id             the id of the profile.
     * @param body           the new data.
     * @param authentication the owner or an admin.
     * @return the changed profile.
     */
    @PutMapping(value = BY_ID, consumes = {MEDIA_TYPE, MediaType.APPLICATION_JSON_VALUE})
    public UserProfileDetailDto update(@PathVariable final UUID id, @RequestBody final UserProfileWriteDto body,
                                       final Authentication authentication) {
        SecurityCaller caller = signedIn(authentication);
        return detail(command.update(id, mapper.toChanges(body), caller), caller);
    }

    /**
     * Changes the roles at the identity provider and in the profile. Every granted and every revoked role needs the
     * permission of the role policy.
     *
     * @param id             the id of the profile.
     * @param body           the new roles.
     * @param authentication a caller whose roles may change the roles.
     * @return the profile with its new roles.
     */
    @PutMapping(value = BY_ID + "/roles", consumes = {MEDIA_TYPE, MediaType.APPLICATION_JSON_VALUE})
    public UserProfileDetailDto changeRoles(@PathVariable final UUID id,
                                            @RequestBody final UserProfileRolesWriteDto body,
                                            final Authentication authentication) {
        SecurityCaller caller = signedIn(authentication);
        return detail(command.changeRoles(id, new LinkedHashSet<>(Optional.ofNullable(body.roles())
                .orElse(List.of())), body.version(), caller), caller);
    }

    /**
     * @param id             the id of the profile.
     * @param authentication an admin.
     * @return the profile with the roles of the identity provider.
     */
    @PostMapping(BY_ID + "/roles/reload")
    public UserProfileDetailDto reloadRoles(@PathVariable final UUID id, final Authentication authentication) {
        SecurityCaller caller = signedIn(authentication);
        return detail(command.reloadRoles(id, caller), caller);
    }

    /**
     * @param id             the id of the profile.
     * @param authentication an admin; never for the own profile.
     * @return the locked profile.
     */
    @PostMapping(BY_ID + "/lock")
    public UserProfileDetailDto lock(@PathVariable final UUID id, final Authentication authentication) {
        SecurityCaller caller = signedIn(authentication);
        return detail(command.lock(id, caller), caller);
    }

    /**
     * @param id             the id of the profile.
     * @param authentication an admin.
     * @return the unlocked profile.
     */
    @PostMapping(BY_ID + "/unlock")
    public UserProfileDetailDto unlock(@PathVariable final UUID id, final Authentication authentication) {
        SecurityCaller caller = signedIn(authentication);
        return detail(command.unlock(id, caller), caller);
    }

    /**
     * Closes the account; it is purged after the retention period unless an admin restores it or sets a retention hold.
     * The owner closes the own account, an admin the account of somebody else.
     *
     * @param id             the id of the profile.
     * @param authentication the owner or an admin; an admin never for the own profile.
     * @return the closed profile.
     */
    @PostMapping(BY_ID + "/close")
    public UserProfileDetailDto close(@PathVariable final UUID id, final Authentication authentication) {
        SecurityCaller caller = signedIn(authentication);
        return detail(lifecycle.close(id, caller), caller);
    }

    /**
     * @param id             the id of the profile.
     * @param body           whether the account is kept beyond its purge time.
     * @param authentication an admin.
     * @return the changed profile.
     */
    @PutMapping(value = BY_ID + "/retention-hold", consumes = {MEDIA_TYPE, MediaType.APPLICATION_JSON_VALUE})
    public UserProfileDetailDto retentionHold(@PathVariable final UUID id,
                                              @RequestBody final UserProfileRetentionHoldWriteDto body,
                                              final Authentication authentication) {
        SecurityCaller caller = signedIn(authentication);
        return detail(lifecycle.setRetentionHold(id, body.hold(), caller), caller);
    }

    /**
     * @param id             the id of the profile.
     * @param page           the zero based page.
     * @param size           the page size, at most 100.
     * @param authentication the owner or an admin.
     * @return a page of the history, the newest event first.
     */
    @GetMapping(BY_ID + "/history")
    public UserProfileHistoryPageDto history(@PathVariable final UUID id,
                                             @RequestParam(defaultValue = "0") final int page,
                                             @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) final int size,
                                             final Authentication authentication) {
        return mapper.toHistoryPage(query.history(id, new PageRequest(page, size), signedIn(authentication)));
    }

    private SecurityCaller signedIn(final Authentication authentication) {
        SecurityCaller caller = callers.from(authentication);
        if (caller.isAnonymous()) {
            throw new UnauthenticatedException();
        }
        return caller;
    }

    private UserProfileDetailDto detail(final UserProfile profile, final SecurityCaller caller) {
        boolean owner = access.owns(caller, profile);
        boolean admin = access.isAdmin(caller);
        return mapper.toDetail(profile, owner || admin, admin,
                query.visibleAttributes(profile, caller));
    }

    /** The request has no signed-in caller. */
    static final class UnauthenticatedException extends RuntimeException {
        UnauthenticatedException() {
            super("Authentication required.");
        }
    }
}
