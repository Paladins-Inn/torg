/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.UserProfileWriteDto;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The time zone of a user profile in the REST API (ADR-044): only the managers of the profile read it, a write keeps
 * the stored zone without the field, and the timestamps of the API stay UTC.
 */
class UserProfileApiTimeZoneTest {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);

    private final UserProfile profile = UserProfile.newFor(ISSUER, "sub-owner", "syn-owner", "SYN Owner", null,
            Set.of(UserRole.HANDLER), "Asia/Tokyo", CLOCK).toBuilder().version(1).build();
    private final OperativeCaller owner = new OperativeCaller("syn-owner", Set.of("HANDLER"), ISSUER, "sub-owner",
            profile.getId());
    private final OperativeCaller stranger = new OperativeCaller("syn-other", Set.of("HANDLER"), ISSUER, "sub-other",
            null);

    @Test
    void theRestApiReadsAndWritesTheZoneForTheManagersOfTheProfile() {
        UserProfileApiMapper api = new UserProfileApiMapperImpl();

        assertThat(api.toDetail(profile, List.of(), owner).timeZone()).isEqualTo("Asia/Tokyo");
        assertThat(api.toDetail(profile.toBuilder().publiclyVisible(true).build(), null, stranger).timeZone())
                .isNull();
        assertThat(api.toChanges(new UserProfileWriteDto("SYN Owner", true, null, null, null, " Europe/Berlin "))
                .timeZone()).isEqualTo("Europe/Berlin");
        assertThat(api.toChanges(new UserProfileWriteDto("SYN Owner", true, null, null, null, " ")).timeZone())
                .isNull();
        assertThat(api.toChanges(new UserProfileWriteDto("SYN Owner", true, null, null, null)).timeZone())
                .isNull();
    }

    @Test
    void theTimestampsOfTheDetailStayUtc() {
        assertThat(new UserProfileApiMapperImpl().toDetail(profile, List.of(), owner).created().getOffset())
                .isEqualTo(ZoneOffset.UTC);
    }
}
