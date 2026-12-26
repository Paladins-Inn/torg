/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.BlacklistedProfileDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileBlacklistDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileCommanderFactionsDto;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.Collection;
import java.util.List;

/**
 * Maps the data that only the DCIS keeps for a user profile, the blacklist and the commander factions, to the DTOs of
 * its sub-resources below the shared profile (ADR-014, ADR-056, ADR-064).
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserProfileExtensionApiMapper {
    /**
     * @param entry a blocked profile.
     * @return its representation.
     */
    BlacklistedProfileDto toBlacklisted(BlacklistEntry entry);

    /**
     * @param profile the profile.
     * @param entries the blocked profiles in the order of the use case.
     * @return the blacklist with the version of the profile.
     */
    @Mapping(target = "version", source = "profile.version")
    @Mapping(target = "blacklist", source = "entries")
    UserProfileBlacklistDto toBlacklist(UserProfile profile, List<BlacklistEntry> entries);

    /**
     * @param profile the profile.
     * @return the commander factions, sorted, with the version of the profile.
     */
    @Mapping(target = "version", source = "version")
    @Mapping(target = "factions", source = "commanderFactions")
    UserProfileCommanderFactionsDto toCommanderFactions(UserProfile profile);

    /**
     * @param slugs the slugs of the factions.
     * @return the slugs, sorted.
     */
    default List<String> sorted(final Collection<String> slugs) {
        return slugs.stream().sorted().toList();
    }
}
