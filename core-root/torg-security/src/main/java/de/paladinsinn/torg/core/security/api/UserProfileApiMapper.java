/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.NotificationChannelPreference;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Map;

/**
 * Converts between the user profiles and the DTOs of their REST API (ADR-014, ADR-064). Timestamps are UTC with
 * seconds and the suffix {@code Z}. The visibility of the fields follows the viewer: the controller passes whether the
 * viewer manages the profile and whether it is an admin.
 */
@Mapper(componentModel = "spring")
public interface UserProfileApiMapper {
    /**
     * @param profile the profile.
     * @return the lean view of the list.
     */
    @Mapping(target = "status", expression = "java(status(profile))")
    UserProfileSummaryDto toSummary(UserProfile profile);

    /**
     * @param profile the profile.
     * @return every field of the resource; {@link #toDetail} removes what the viewer may not see.
     */
    @Mapping(target = "status", expression = "java(status(profile))")
    @Mapping(target = "driveThruRpgKeyStored", expression = "java(profile.hasDriveThruRpgApiKey())")
    UserProfileDetailDto toFullDetail(UserProfile profile);

    /**
     * @param profile    the profile.
     * @param manages    whether the viewer is the owner or an admin.
     * @param admin      whether the viewer is an admin.
     * @param attributes the attributes that the viewer may see.
     * @return the fields that the viewer may see.
     */
    default UserProfileDetailDto toDetail(final UserProfile profile, final boolean manages, final boolean admin,
                                          final Map<String, String> attributes) {
        return toDetail(profile, manages, manages, admin, true, attributes);
    }

    /**
     * @param profile      the profile.
     * @param manages      whether the viewer manages the profile: the owner, an admin, or a manager.
     * @param contact      whether the viewer sees the contact data: the owner or an admin.
     * @param admin        whether the viewer is an admin.
     * @param driveThruKey whether the application offers the DriveThruRPG API key.
     * @param attributes   the attributes that the viewer may see.
     * @return the fields that the viewer may see.
     */
    @SuppressWarnings("java:S107") // the profile and the permissions of the viewer
    default UserProfileDetailDto toDetail(final UserProfile profile, final boolean manages, final boolean contact,
                                          final boolean admin, final boolean driveThruKey,
                                          final Map<String, String> attributes) {
        UserProfileDetailDto full = toFullDetail(profile);
        return new UserProfileDetailDto(full.id(), full.userName(), full.name(), full.roles(), full.status(),
                manages ? full.version() : null, manages ? full.publiclyVisible() : null,
                manages ? full.timeZone() : null, contact ? full.email() : null, contact ? full.discordId() : null,
                contact && driveThruKey ? full.driveThruRpgKeyStored() : null,
                contact ? full.preferredNotificationChannel() : null,
                manages ? Map.copyOf(attributes) : null,
                manages ? full.created() : null, manages ? full.modified() : null,
                admin ? full.issuer() : null, admin ? full.subject() : null, admin ? full.locked() : null,
                admin ? full.closedAt() : null, admin ? full.purgeAfter() : null,
                admin ? full.retentionHold() : null);
    }

    /**
     * @param page the page of the use case.
     * @return the page of the API.
     */
    default UserProfilePageDto toPage(final Page<UserProfile> page) {
        return new UserProfilePageDto(page.content().stream().map(this::toSummary).toList(), page.page(),
                page.size(), page.totalElements(), page.totalPages());
    }

    /**
     * @param event an event of the history.
     * @return the event of the API.
     */
    @Mapping(target = "creator", source = "creatorProfileId")
    @Mapping(target = "hasChanges", expression = "java(event.revision() != null)")
    UserProfileHistoryEntryDto toHistoryEntry(ProfileHistoryEvent event);

    /**
     * @param changes the changes of an entry that the caller may see.
     * @return the changes of the API.
     */
    ProfileChangesDto toChanges(ProfileChanges changes);

    /**
     * @param change the change of one field.
     * @return the change of the API: timestamps in UTC, the roles as they are, and the channel as in the profile.
     */
    default ProfileChangesDto.Change toChange(final ProfileChanges.Change change) {
        boolean channel = "preferredNotificationChannel".equals(change.field());
        return new ProfileChangesDto.Change(change.field(), changeValue(change.before(), channel),
                changeValue(change.after(), channel), change.beforeHidden() ? Boolean.TRUE : null);
    }

    private Object changeValue(final Object value, final boolean channel) {
        if (value instanceof Instant time) {
            return timestamp(time);
        }
        return channel && value != null ? value.toString().toLowerCase(Locale.ROOT) : value;
    }

    /**
     * @param visibility the visibility of an entry.
     * @return its slug, for example {@code private}.
     */
    default String visibility(final HistoryVisibility visibility) {
        return visibility.slug();
    }

    /**
     * @param page the page of the use case.
     * @return the page of the API.
     */
    default UserProfileHistoryPageDto toHistoryPage(final Page<ProfileHistoryEvent> page) {
        return new UserProfileHistoryPageDto(page.content().stream().map(this::toHistoryEntry).toList(),
                page.page(), page.size(), page.totalElements(), page.totalPages());
    }

    /**
     * @param body the body of the request.
     * @return the changes; a blank time zone and an absent preferred notification channel keep the stored ones.
     */
    default UserProfileChanges toChanges(final UserProfileWriteDto body) {
        String zone = body.timeZone() == null || body.timeZone().isBlank() ? null : body.timeZone();
        return new UserProfileChanges(body.version(), body.name(), Boolean.TRUE.equals(body.publiclyVisible()), zone,
                body.attributes(), body.preferredNotificationChannel());
    }

    /**
     * @param channel the preferred notification channel.
     * @return its value in the API, for example {@code discord}; {@code null} without a preference.
     */
    default String channel(final NotificationChannelPreference channel) {
        return channel == null ? null : channel.value();
    }

    /**
     * @param profile the profile.
     * @return {@code closed}, {@code locked}, or {@code active}.
     */
    default String status(final UserProfile profile) {
        if (profile.isClosed()) {
            return "closed";
        }
        return profile.isLocked() ? "locked" : "active";
    }

    /**
     * @param type the type of an event.
     * @return the type in lower case with hyphens.
     */
    default String type(final ProfileHistoryType type) {
        return type.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /**
     * @param value a timestamp.
     * @return the timestamp in UTC with seconds and the suffix {@code Z}; {@code null} for {@code null}.
     */
    default String timestamp(final Instant value) {
        return value == null ? null : value.truncatedTo(ChronoUnit.SECONDS).toString();
    }
}
