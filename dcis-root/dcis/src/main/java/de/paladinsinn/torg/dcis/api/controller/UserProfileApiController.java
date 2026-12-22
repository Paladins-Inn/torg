/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.UserProfileDetailDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileOwnRolesWriteDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfilePageDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileResignationDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileRolesWriteDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.UserProfileApiMapper;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileVisibility;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The user profiles as REST resource (ADR-006, ADR-008, ADR-056). Profiles are global: no request takes a faction.
 * The login of the web UI creates a profile, so there is no request that creates one. Reading is public; the use cases
 * decide which profiles the caller sees, and {@link UserProfileVisibility} which of their fields. Thin controller:
 * HTTP mapping only, every decision is made by the use cases.
 */
@RestController
@RequestMapping(
        value = UserProfileApiController.BASE,
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class UserProfileApiController {
    /** The path of the user profile resource. */
    public static final String BASE = "/api/user-profile";

    private final UserProfileQuery query;
    private final UserProfileCommand command;
    private final UserProfileApiMapper mapper;
    private final OperativeCallerFactory callers;

    /**
     * @param role           only profiles with this role; absent for all roles.
     * @param includeDeleted whether deactivated profiles are listed too ({@code JUDGE} and {@code ADMIN} only).
     * @param page           the zero based page.
     * @param size           the page size, at most 100.
     * @param authentication the caller, if any.
     * @return a page of the profiles the caller may see, ordered by name.
     */
    @GetMapping
    public UserProfilePageDto list(
            @RequestParam(required = false) final String role,
            @RequestParam(defaultValue = "false") final boolean includeDeleted,
            @RequestParam(defaultValue = "0") final int page,
            @RequestParam(defaultValue = "20") final int size,
            final Authentication authentication) {
        return mapper.toPage(query.list(new UserProfileFilter(mapper.toRoleFilter(role), includeDeleted),
                new PageRequest(page, Math.min(size, OperativeApiController.MAX_PAGE_SIZE)),
                callers.from(authentication)));
    }

    /**
     * @param authentication the caller.
     * @return the own profile of the caller, deactivated or not.
     */
    @GetMapping("/me")
    public UserProfileDetailDto me(final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        return detail(query.findOwn(caller).orElseThrow(() -> new UserProfileNotFoundException(null)), caller);
    }

    /**
     * @param id             the id of the profile.
     * @param authentication the caller, if any.
     * @return the profile with the fields the caller may see.
     */
    @GetMapping("/{id}")
    public UserProfileDetailDto get(@PathVariable final UUID id, final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        return detail(query.get(id, caller), caller);
    }

    /**
     * @param id             the id of the profile.
     * @param body           the new name, visibility, and blacklist, the version read, and the history text.
     * @param authentication the owner, a judge, or an admin.
     * @return the changed profile.
     */
    @PutMapping(value = "/{id}", consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public UserProfileDetailDto update(
            @PathVariable final UUID id,
            @RequestBody final UserProfileWriteDto body,
            final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        UserProfile changed = command.update(id, mapper.toChanges(body), body.historyEntry(), caller);
        if (body.commanderFactions() != null) {
            changed = command.updateCommanderFactions(id, Set.copyOf(body.commanderFactions()), changed.getVersion(),
                    caller);
        }
        return detail(changed, caller);
    }

    /**
     * Deactivates the profile; a profile that does not exist answers as if it had been deactivated.
     *
     * @param id             the id of the profile.
     * @param authentication the owner, a judge, or an admin.
     * @return no content.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable final UUID id, final Authentication authentication) {
        command.delete(id, callers.from(authentication));
        return ResponseEntity.noContent().build();
    }

    /**
     * @param id             the id of the profile.
     * @param authentication the owner, a judge, or an admin.
     * @return the active profile.
     */
    @PostMapping("/{id}/restore")
    public UserProfileDetailDto restore(@PathVariable final UUID id, final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        return detail(command.restore(id, caller), caller);
    }

    /**
     * Strict: every role that the body grants or removes needs the permission of the caller
     * ({@code UserProfileRolePolicy}); otherwise the request answers {@code 403}, and {@code 404} for a profile that
     * the caller may not see.
     *
     * @param id             the id of the profile.
     * @param body           the new roles, the version read, and the history text.
     * @param authentication an admin, an orga (only the role {@code JUDGE} of other profiles), or the owner.
     * @return the profile with its new roles.
     */
    @PutMapping(value = "/{id}/roles", consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public UserProfileDetailDto changeRoles(
            @PathVariable final UUID id,
            @RequestBody final UserProfileRolesWriteDto body,
            final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        return detail(command.changeRoles(id, mapper.toRoles(body.roles()), body.version(), body.historyEntry(),
                caller), caller);
    }

    /**
     * The self-service of the roles of the own profile: the body decides {@code HANDLER} and {@code COMMANDER}.
     *
     * @param id             the id of the own profile.
     * @param body           the wanted self-service roles and the version read.
     * @param authentication the owner.
     * @return the profile with its new roles.
     */
    @PutMapping(value = "/{id}/own-roles", consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public UserProfileDetailDto changeOwnRoles(
            @PathVariable final UUID id,
            @RequestBody final UserProfileOwnRolesWriteDto body,
            final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        return detail(command.changeOwnRoles(id, mapper.toRoles(body.roles()), body.version(), caller), caller);
    }

    /**
     * The holder resigns the role {@code JUDGE} or {@code ORGA} of the own profile.
     *
     * @param id             the id of the own profile.
     * @param body           the role and the version read.
     * @param authentication the owner.
     * @return the profile without the role.
     */
    @PostMapping(value = "/{id}/resign", consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public UserProfileDetailDto resign(
            @PathVariable final UUID id,
            @RequestBody final UserProfileResignationDto body,
            final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        return detail(command.resign(id, mapper.toRole(body.role()), body.version(), caller), caller);
    }

    /**
     * @param id             the id of the profile.
     * @param authentication a judge or an admin.
     * @return the profile with the roles of the identity provider.
     */
    @PostMapping("/{id}/roles/reload")
    public UserProfileDetailDto reloadRoles(@PathVariable final UUID id, final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        return detail(command.reloadRoles(id, caller), caller);
    }

    /** Only the owner, {@code JUDGE}, and {@code ADMIN} see the blacklist; only for them is it read. */
    private UserProfileDetailDto detail(final UserProfile profile, final OperativeCaller caller) {
        List<BlacklistEntry> blacklist = UserProfileVisibility.manages(caller, profile)
                ? query.blacklisted(profile.getId(), caller) : null;
        return mapper.toDetail(profile, blacklist, caller);
    }
}
