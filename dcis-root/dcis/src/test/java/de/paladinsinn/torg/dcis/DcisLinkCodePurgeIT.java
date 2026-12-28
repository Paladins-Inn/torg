/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.core.security.purge.ProfilePurgeJob;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Clock;
import java.util.EnumSet;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The wiring of the purge of expired Discord link codes in the DCIS (ADR-064, ADR-038) on PostgreSQL: the purge job
 * deletes an expired code of an active profile and keeps a valid one. The mechanics of the deletion are tested in
 * {@code torg-security}; this test proves only that the DCIS job reaches them.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DcisLinkCodePurgeIT {
    private static final Clock CLOCK = Clock.systemUTC();

    @Autowired
    private ProfilePurgeJob job;
    @Autowired
    private UserProfilePersistencePort profiles;
    @Autowired
    private de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort sharedProfiles;
    @Autowired
    private JdbcTemplate jdbc;

    private UUID profileId;

    @AfterEach
    void removeTestData() {
        if (profileId != null) {
            jdbc.update("DELETE FROM torg_user_profile_link_code WHERE user_profile_id = ?", profileId);
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ? OR creator_profile_id = ?", profileId,
                    profileId);
            jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", profileId);
        }
    }

    @Test
    void anExpiredLinkCodeIsDeletedAndAValidOneStays() {
        String unique = UUID.randomUUID().toString();
        UserProfile created = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub-" + unique,
                "u-" + unique, "SYN link", null, EnumSet.of(UserRole.HANDLER), CLOCK);
        profileId = SharedTestProfiles.store(sharedProfiles, profiles, created).getId();
        String expired = "syn-expired-" + unique;
        String valid = "syn-valid-" + unique;
        insertCode(expired, "now() - interval '1 hour'");
        insertCode(valid, "now() + interval '10 minutes'");

        job.purge();

        assertThat(count(expired)).as("the expired code is gone").isZero();
        assertThat(count(valid)).as("the valid code stays").isOne();
    }

    private void insertCode(final String digest, final String expires) {
        jdbc.update("INSERT INTO torg_user_profile_link_code (code_digest, user_profile_id, purpose, expires)"
                + " VALUES (?, ?, 'discord', " + expires + ")", digest, profileId);
    }

    private int count(final String digest) {
        Integer result = jdbc.queryForObject("SELECT count(*) FROM torg_user_profile_link_code WHERE code_digest = ?",
                Integer.class, digest);
        return result == null ? 0 : result;
    }
}
