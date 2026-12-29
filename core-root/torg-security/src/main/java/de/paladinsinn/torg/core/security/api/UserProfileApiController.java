/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The user profiles as REST resource (ADR-006, ADR-008, ADR-064) below {@code torg.security.api.base-path} (default
 * {@value #DEFAULT_BASE_PATH}): the list (admin, and the lean list of the roles of the profile list of the role
 * policy), the own profile, one profile, the change of the own data, the roles of the role policy with the
 * self-service and the resignation of the owner, the lock of the admin, the closing and the restore of an account, the
 * retention hold of the admin, and the history with its manual entries. Every request needs a signed-in caller (401
 * otherwise), except the reads of the list, a profile, and its history when the application shows public profiles
 * (ADR-056); the use cases decide every permission. The login creates the profiles, so no request creates one; there is
 * no request for the API keys. Thin controller: HTTP mapping only. The application secures the path as well.
 */
@RestController
@RequestMapping(value = "${torg.security.api.base-path:" + UserProfileApiController.DEFAULT_BASE_PATH + "}",
        produces = {UserProfileApiController.MEDIA_TYPE, MediaType.APPLICATION_JSON_VALUE})
public class UserProfileApiController {
    /** The default base path. */
    public static final String DEFAULT_BASE_PATH = "/api/user-profile";
    /** The versioned media type of the bodies (ADR-008, IANA PEN 33132). */
    public static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    /** The default page size. */
    public static final int DEFAULT_PAGE_SIZE = 20;
    /** The largest page size; the web pages allow larger pages. */
    public static final int MAX_PAGE_SIZE = 100;
    static final String BY_ID = "/{id:[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}}";

    private final UserProfileQuery query;
    private final UserProfileCommand command;
    private final AccountLifecycle lifecycle;
    private final ProfileAccess access;
    private final UserProfileApiMapper mapper;
    private final SecurityCallerFactory callers;
    /** Whether the application offers the DriveThruRPG API key of the owner. */
    private final boolean driveThruKey;

    /**
     * A controller of an application that offers the DriveThruRPG API key.
     *
     * @param query     the queries of the profiles.
     * @param command   the changes of the profiles.
     * @param lifecycle the account lifecycle.
     * @param access    who sees what.
     * @param mapper    the mapper of the DTOs.
     * @param callers   builds the caller from the authentication.
     */
    public UserProfileApiController(final UserProfileQuery query, final UserProfileCommand command,
                                    final AccountLifecycle lifecycle, final ProfileAccess access,
                                    final UserProfileApiMapper mapper, final SecurityCallerFactory callers) {
        this(query, command, lifecycle, access, mapper, callers, true);
    }

    /**
     * @param query        the queries of the profiles.
     * @param command      the changes of the profiles.
     * @param lifecycle    the account lifecycle.
     * @param access       who sees what.
     * @param mapper       the mapper of the DTOs.
     * @param callers      builds the caller from the authentication.
     * @param driveThruKey whether the application offers the DriveThruRPG API key of the owner.
     */
    @SuppressWarnings("java:S107") // the controller uses the ports, the mapper, and one switch
    public UserProfileApiController(final UserProfileQuery query, final UserProfileCommand command,
                                    final AccountLifecycle lifecycle, final ProfileAccess access,
                                    final UserProfileApiMapper mapper, final SecurityCallerFactory callers,
                                    final boolean driveThruKey) {
        this.query = query;
        this.command = command;
        this.lifecycle = lifecycle;
        this.access = access;
        this.mapper = mapper;
        this.callers = callers;
        this.driveThruKey = driveThruKey;
    }

    /**
     * @param text           only profiles whose name or user name contains the text.
     * @param role           only profiles with this role.
     * @param includeLocked  whether locked profiles are listed too (admin only).
     * @param includeClosed  whether closed profiles are listed too (admin only).
     * @param page           the zero based page.
     * @param size           the page size, at most 100.
     * @param parameters     every parameter, for the additional filter and sort key of the application.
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
            @RequestParam final Map<String, String> parameters,
            final Authentication authentication) {
        SecurityCaller caller = reader(authentication);
        return mapper.toPage(query.list(new UserProfileFilter(role == null || role.isBlank() ? null : role, text,
                includeLocked, includeClosed, query.listChoice(parameters::get, caller)), pageOf(page, size),
                caller));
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
        SecurityCaller caller = reader(authentication);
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
                .orElse(List.of())), caller), caller);
    }

    /**
     * The owner resigns a role of the own profile (ADR-056).
     *
     * @param id             the id of the own profile.
     * @param body           the role.
     * @param authentication the owner.
     * @return the profile without the role.
     */
    @PostMapping(value = BY_ID + "/resign", consumes = {MEDIA_TYPE, MediaType.APPLICATION_JSON_VALUE})
    public UserProfileDetailDto resign(@PathVariable final UUID id, @RequestBody final UserProfileResignWriteDto body,
                                       final Authentication authentication) {
        SecurityCaller caller = signedIn(authentication);
        return detail(command.resignRole(id, body.role(), caller), caller);
    }

    /**
     * @param id             the id of the profile.
     * @param authentication an admin or a manager.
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
     * Opens a closed account again.
     *
     * @param id             the id of the profile.
     * @param authentication an admin, a restore role, or the owner if the application lets owners restore.
     * @return the restored profile.
     */
    @PostMapping(BY_ID + "/restore")
    public UserProfileDetailDto restore(@PathVariable final UUID id, final Authentication authentication) {
        SecurityCaller caller = signedIn(authentication);
        return detail(command.restore(id, caller), caller);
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
     * @param visibility     only entries of this visibility ({@code public}, {@code private}, {@code secret});
     *                       all if absent.
     * @param page           the zero based page.
     * @param size           the page size, at most 100.
     * @param authentication a caller who reads the history.
     * @return a page of the history that the caller reads, the newest event first.
     */
    @GetMapping(BY_ID + "/history")
    public UserProfileHistoryPageDto history(@PathVariable final UUID id,
                                             @RequestParam(required = false) final String visibility,
                                             @RequestParam(defaultValue = "0") final int page,
                                             @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) final int size,
                                             final Authentication authentication) {
        SecurityCaller caller = reader(authentication);
        PageRequest request = pageOf(page, size);
        return mapper.toHistoryPage(visibility == null ? query.history(id, request, caller)
                : query.history(id, visibilityOf(visibility), request, caller));
    }

    /**
     * Adds a manual entry to the history (ADR-053); the role policy decides who writes which visibility.
     *
     * @param id             the id of the profile.
     * @param body           the visibility and the text.
     * @param authentication a caller with a profile who reads the history.
     * @return the stored entry.
     */
    @PostMapping(value = BY_ID + "/history", consumes = {MEDIA_TYPE, MediaType.APPLICATION_JSON_VALUE})
    @ResponseStatus(HttpStatus.CREATED)
    public UserProfileHistoryEntryDto addHistoryEntry(@PathVariable final UUID id,
                                                      @RequestBody final UserProfileHistoryWriteDto body,
                                                      final Authentication authentication) {
        SecurityCaller caller = signedIn(authentication);
        HistoryVisibility visibility = body.visibility() == null ? null : visibilityOf(body.visibility());
        return mapper.toHistoryEntry(command.addHistoryEntry(id, visibility, body.data(), caller));
    }

    private static PageRequest pageOf(final int page, final int size) {
        return new PageRequest(page, Math.min(size, MAX_PAGE_SIZE));
    }

    private static HistoryVisibility visibilityOf(final String slug) {
        return HistoryVisibility.ofSlug(slug).orElseThrow(() -> new InvalidProfileException(List.of(Violation.of(
                "visibility", Violation.NOT_ALLOWED,
                Arrays.stream(HistoryVisibility.values()).map(HistoryVisibility::slug).toList()))));
    }

    /** A reader: anonymous callers only if the application shows public profiles (ADR-056). */
    private SecurityCaller reader(final Authentication authentication) {
        SecurityCaller caller = callers.from(authentication);
        if (caller.isAnonymous() && !access.publicProfiles()) {
            throw new UnauthenticatedException();
        }
        return caller;
    }

    private SecurityCaller signedIn(final Authentication authentication) {
        SecurityCaller caller = callers.from(authentication);
        if (caller.isAnonymous()) {
            throw new UnauthenticatedException();
        }
        return caller;
    }

    private UserProfileDetailDto detail(final UserProfile profile, final SecurityCaller caller) {
        return mapper.toDetail(profile, access.manages(caller, profile), access.seesContactData(caller, profile),
                access.isAdmin(caller), driveThruKey, query.visibleAttributes(profile, caller));
    }

    /** The request has no signed-in caller. */
    static final class UnauthenticatedException extends RuntimeException {
        UnauthenticatedException() {
            super("Authentication required.");
        }
    }
}
