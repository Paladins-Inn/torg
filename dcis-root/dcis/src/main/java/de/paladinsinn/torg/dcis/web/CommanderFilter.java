/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.web.model.Option;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The commander filter of the lists (ADR-056): the commander is a user profile, named by its id. The filter accepts
 * only a profile that the reader may see ({@code UserProfileVisibility.sees}); an id of a profile that the reader may
 * not see is rejected like an unknown one, so the filter reveals nothing about hidden profiles.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CommanderFilter {
    /** The number of profiles read per request when the options are collected. */
    static final int CHUNK = 100;

    private final UserProfileQuery profiles;

    /**
     * @param value  the submitted id of the user profile of the commander; {@code null} or blank for none.
     * @param caller the reader.
     * @return the user profile of the commander; empty if no commander is given.
     * @throws InvalidFilterException if the value is no id, or names a profile that does not exist or that the reader
     *                                may not see.
     */
    public Optional<UserProfile> commander(final String value, final OperativeCaller caller) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(profiles.get(UUID.fromString(value.strip()), caller));
        } catch (IllegalArgumentException | UserProfileNotFoundException | OperativeAccessDeniedException e) {
            log.info("Commander filter rejected: no visible user profile. caller={}", caller.logId());
            throw new InvalidFilterException("commander");
        }
    }

    /**
     * @param selected the selected commander; {@code null} for none.
     * @param caller   the reader.
     * @param all      the label of the option without commander.
     * @return the options of the filter: none, the profiles with the role commander that the reader may see, ordered
     *         by name, and the selected profile if it has not the role.
     */
    public List<Option> options(final UserProfile selected, final OperativeCaller caller, final String all) {
        List<Option> result = new ArrayList<>();
        result.add(new Option("", all, selected == null));
        boolean selectedListed = false;
        int page = 0;
        Page<UserProfile> found;
        do {
            found = profiles.list(new UserProfileFilter(UserRole.COMMANDER, false), new PageRequest(page, CHUNK),
                    caller);
            for (UserProfile profile : found.content()) {
                boolean isSelected = selected != null && selected.getId().equals(profile.getId());
                selectedListed |= isSelected;
                result.add(new Option(profile.getId().toString(), profile.getName(), isSelected));
            }
            page++;
        } while (page < found.totalPages());
        if (selected != null && !selectedListed) {
            result.add(1, new Option(selected.getId().toString(), selected.getName(), true));
        }
        return result;
    }
}
