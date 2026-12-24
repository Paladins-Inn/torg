/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.BlacklistedProfileDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileDetailDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfilePageDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileWriteDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileVisibility;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Maps between the user profiles and the DTOs of the user profile resource (ADR-014, ADR-056). The rules of
 * {@link UserProfileVisibility} decide which fields of a profile the caller sees; the use cases have already decided
 * that the caller sees the profile at all.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR,
        imports = UserProfileVisibility.class)
public interface UserProfileApiMapper {
    /**
     * @param profile the profile.
     * @return the list representation.
     */
    @Mapping(target = "deleted", expression = "java(profile.isDeleted())")
    @Mapping(target = "deletedAt", expression = "java(profile.getDeleted())")
    UserProfileSummaryDto toSummary(UserProfile profile);

    /**
     * @param page the page of profiles.
     * @return the page representation.
     */
    @Mapping(target = "totalPages", expression = "java(page.totalPages())")
    UserProfilePageDto toPage(Page<UserProfile> page);

    /**
     * @param profiles the profiles of a page.
     * @return their list representations.
     */
    List<UserProfileSummaryDto> toSummaries(List<UserProfile> profiles);

    /**
     * @param profile   the profile.
     * @param blacklist the blocked profiles; {@code null} if the caller may not see the blacklist. An entry has no name
     *                  if the caller may not see the blocked profile.
     * @param caller    the reader, deciding which fields are visible.
     * @return the detail representation.
     */
    @Mapping(target = "id", source = "profile.id")
    @Mapping(target = "name", source = "profile.name")
    @Mapping(target = "userName", source = "profile.userName")
    @Mapping(target = "publiclyVisible", source = "profile.publiclyVisible")
    @Mapping(target = "roles", source = "profile.roles")
    @Mapping(target = "created", source = "profile.created")
    @Mapping(target = "modified", source = "profile.modified")
    @Mapping(target = "deleted", expression = "java(profile.isDeleted())")
    @Mapping(target = "deletedAt", expression = "java(profile.getDeleted())")
    @Mapping(target = "email",
            expression = "java(UserProfileVisibility.seesContact(caller, profile) ? profile.getEmail() : null)")
    @Mapping(target = "discordId",
            expression = "java(UserProfileVisibility.seesContact(caller, profile) ? profile.getDiscordId() : null)")
    @Mapping(target = "issuer",
            expression = "java(UserProfileVisibility.seesIdentity(caller) ? profile.getIssuer() : null)")
    @Mapping(target = "subject",
            expression = "java(UserProfileVisibility.seesIdentity(caller) ? profile.getSubject() : null)")
    @Mapping(target = "blacklist", source = "blacklist")
    @Mapping(target = "timeZone",
            expression = "java(UserProfileVisibility.manages(caller, profile) ? profile.getTimeZone() : null)")
    UserProfileDetailDto toDetail(UserProfile profile, List<BlacklistEntry> blacklist, @Context OperativeCaller caller);

    /**
     * @param entry a blocked profile.
     * @return its id, and its name if the caller may see the blocked profile.
     */
    BlacklistedProfileDto toBlacklisted(BlacklistEntry entry);

    /**
     * @param entries the blocked profiles.
     * @return their ids, and the names the caller may see.
     */
    List<BlacklistedProfileDto> toBlacklist(List<BlacklistEntry> entries);

    /**
     * @param dto the submitted fields.
     * @return the changes of the use case; a missing visibility counts as not public, a missing blacklist as empty, a
     *         missing or blank time zone keeps the stored zone.
     */
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "publiclyVisible", expression = "java(Boolean.TRUE.equals(dto.publiclyVisible()))")
    @Mapping(target = "timeZone",
            expression = "java(dto.timeZone() == null || dto.timeZone().isBlank() ? null : dto.timeZone().strip())")
    UserProfileChanges toChanges(UserProfileWriteDto dto);

    /**
     * @param roles the roles of a profile.
     * @return their names in the order of {@link UserRole}.
     */
    default List<String> toRoleNames(final Set<UserRole> roles) {
        return roles.stream().sorted().map(UserRole::name).toList();
    }

    /**
     * @param names the role names of a request; {@code null} for none.
     * @return the roles; {@code null} for {@code null}, so that the use case reports the missing roles.
     * @throws IllegalArgumentException if a name names no role (answered with 400).
     */
    default Set<UserRole> toRoles(final List<String> names) {
        if (names == null) {
            return null;
        }
        Set<UserRole> result = EnumSet.noneOf(UserRole.class);
        names.forEach(name -> result.add(toRole(name)));
        return result;
    }

    /**
     * @param name the role filter of a list request; may be {@code null} or blank.
     * @return the role; {@code null} for {@code null} or blank, which lists all roles.
     * @throws IllegalArgumentException if the name names no role (answered with 400).
     */
    default UserRole toRoleFilter(final String name) {
        return name == null || name.isBlank() ? null : toRole(name);
    }

    /**
     * @param name the role name of a request, for example {@code COMMANDER}.
     * @return the role.
     * @throws IllegalArgumentException if the name names no role (answered with 400).
     */
    default UserRole toRole(final String name) {
        return UserRole.of(name).orElseThrow(() -> new IllegalArgumentException("Unknown role: " + name));
    }
}
