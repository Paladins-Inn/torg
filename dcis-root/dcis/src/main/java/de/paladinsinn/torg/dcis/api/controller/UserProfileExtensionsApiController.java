/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import de.paladinsinn.torg.dcis.api.dto.UserProfileBlacklistDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileBlacklistWriteDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileCommanderFactionsDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileCommanderFactionsWriteDto;
import de.paladinsinn.torg.dcis.api.mapper.UserProfileExtensionApiMapper;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The blacklist and the commander factions of a user profile as sub-resources of the DCIS below the shared REST
 * contract of the profiles of torg-security (ADR-006, ADR-008, ADR-056, ADR-064). Thin controller: HTTP mapping only;
 * the use cases decide who reads and changes them, and a profile that the caller may not see answers 404.
 */
@RestController
@RequestMapping(
        value = UserProfileActivitiesApiController.BASE + "/{id}",
        produces = {OperativeApiController.MEDIA_TYPE, "application/json"})
@RequiredArgsConstructor
public class UserProfileExtensionsApiController {
    private static final String BLACKLIST = "/blacklist";
    private static final String COMMANDER_FACTIONS = "/commander-factions";

    private final UserProfileQuery query;
    private final UserProfileCommand command;
    private final UserProfileExtensionApiMapper mapper;
    private final OperativeCallerFactory callers;

    /**
     * @param id             the id of the profile.
     * @param authentication the owner, a judge, or an admin.
     * @return the blacklist of the profile.
     */
    @GetMapping(BLACKLIST)
    public UserProfileBlacklistDto blacklist(@PathVariable final UUID id, final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        UserProfile profile = query.get(id, caller);
        return mapper.toBlacklist(profile, query.blacklisted(id, caller));
    }

    /**
     * @param id             the id of the profile.
     * @param body           the new blacklist, the version, and the text of the history entry.
     * @param authentication the owner, a judge, or an admin.
     * @return the changed blacklist.
     */
    @PutMapping(value = BLACKLIST, consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public UserProfileBlacklistDto updateBlacklist(
            @PathVariable final UUID id,
            @RequestBody final UserProfileBlacklistWriteDto body,
            final Authentication authentication) {
        OperativeCaller caller = callers.from(authentication);
        Set<UUID> blacklist = body.blacklist() == null ? Set.of() : Set.copyOf(body.blacklist());
        UserProfile changed = command.updateBlacklist(id, blacklist, body.version(), body.historyEntry(), caller);
        return mapper.toBlacklist(changed, query.blacklisted(id, caller));
    }

    /**
     * @param id             the id of the profile.
     * @param authentication the caller, if any.
     * @return the commander factions of the profile; public like the profile.
     */
    @GetMapping(COMMANDER_FACTIONS)
    public UserProfileCommanderFactionsDto commanderFactions(
            @PathVariable final UUID id, final Authentication authentication) {
        return mapper.toCommanderFactions(query.get(id, callers.from(authentication)));
    }

    /**
     * @param id             the id of the profile.
     * @param body           the new commander factions and the version.
     * @param authentication the owner or an admin.
     * @return the changed commander factions.
     * @throws IllegalArgumentException if the body names no factions (400).
     */
    @PutMapping(value = COMMANDER_FACTIONS, consumes = {OperativeApiController.MEDIA_TYPE, "application/json"})
    public UserProfileCommanderFactionsDto updateCommanderFactions(
            @PathVariable final UUID id,
            @RequestBody final UserProfileCommanderFactionsWriteDto body,
            final Authentication authentication) {
        List<String> factions = body.factions();
        if (factions == null) {
            throw new IllegalArgumentException("The commander factions are required.");
        }
        return mapper.toCommanderFactions(command.updateCommanderFactions(id, Set.copyOf(factions), body.version(),
                callers.from(authentication)));
    }
}
