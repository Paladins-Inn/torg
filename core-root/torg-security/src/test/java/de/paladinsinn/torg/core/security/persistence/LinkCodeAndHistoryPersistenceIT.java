/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.LinkCode;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The one-time link codes and the history of the user profiles against PostgreSQL (ADR-064): a new code replaces the
 * older codes of the same profile and purpose, a code is found by one of its candidate digests and its purpose, expired
 * codes are purged, and the history lists the newest event first, page by page. All data is synthetic.
 */
class LinkCodeAndHistoryPersistenceIT extends SecurityPersistenceTestSupport {
    private static final String OTHER_PURPOSE = "syn-purpose";

    @Autowired
    private LinkCodePersistencePort codes;
    @Autowired
    private ProfileHistoryPersistencePort history;
    @Autowired
    private UserProfilePersistencePort profiles;

    private UUID owner;

    @BeforeEach
    void createOwner() {
        UserProfile profile = newProfile("syn-owner");
        owner = profiles.save(profile, event(profile.getId(), ProfileHistoryType.CREATED)).getId();
    }

    private static String digest(final char digit) {
        return String.valueOf(digit).repeat(64);
    }

    @Test
    void aNewCodeReplacesTheOlderCodesOfTheSamePurpose() {
        Instant expires = now().plusSeconds(600);
        codes.replace(new LinkCode(digest('1'), owner, LinkCode.DISCORD, expires));
        codes.replace(new LinkCode(digest('2'), owner, OTHER_PURPOSE, expires));
        codes.replace(new LinkCode(digest('3'), owner, LinkCode.DISCORD, expires));

        assertThat(codes.find(List.of(digest('1')), LinkCode.DISCORD)).isEmpty();
        assertThat(codes.find(List.of(digest('9'), digest('3')), LinkCode.DISCORD))
                .contains(new LinkCode(digest('3'), owner, LinkCode.DISCORD, expires));
        assertThat(codes.find(List.of(digest('3')), OTHER_PURPOSE)).isEmpty();
        assertThat(codes.find(List.of(digest('2')), OTHER_PURPOSE)).isPresent();
        assertThat(codes.find(List.of(), LinkCode.DISCORD)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_user_profile_link_code", Integer.class))
                .isEqualTo(2);
    }

    @Test
    void aUsedCodeIsDeletedAndExpiredCodesArePurged() {
        Instant now = now();
        LinkCode used = new LinkCode(digest('1'), owner, LinkCode.DISCORD, now.plusSeconds(600));
        codes.replace(used);
        codes.replace(new LinkCode(digest('2'), owner, OTHER_PURPOSE, now));
        codes.replace(new LinkCode(digest('3'), owner, "syn-later", now.plusSeconds(1)));

        codes.delete(used);
        codes.delete(used);

        assertThat(codes.find(List.of(digest('1')), LinkCode.DISCORD)).isEmpty();
        assertThat(codes.purgeExpired(now)).as("expired at or before the time").isOne();
        assertThat(codes.find(List.of(digest('3')), "syn-later")).isPresent();
        assertThat(codes.purgeExpired(now)).isZero();
    }

    @Test
    void theHistoryListsTheNewestEventFirst() {
        UserProfile stored = profiles.findById(owner).orElseThrow();
        for (int i = 1; i <= 4; i++) {
            stored = profiles.save(stored.withRetentionHold(i % 2 == 1, CLOCK), new ProfileHistoryEvent(
                    UUID.randomUUID(), owner, null, ProfileHistoryType.MODIFIED, "SYN " + i,
                    now().plusSeconds(i)));
        }

        Page<ProfileHistoryEvent> first = history.findByProfile(owner, new PageRequest(0, 2));
        Page<ProfileHistoryEvent> last = history.findByProfile(owner, new PageRequest(2, 2));

        assertThat(first.totalElements()).isEqualTo(5);
        assertThat(first.content()).extracting(ProfileHistoryEvent::data).containsExactly("SYN 4", "SYN 3");
        assertThat(first.content().getFirst().creatorProfileId()).isNull();
        assertThat(first.page()).isZero();
        assertThat(first.size()).isEqualTo(2);
        assertThat(last.content()).singleElement().satisfies(event -> {
            assertThat(event.type()).isEqualTo(ProfileHistoryType.CREATED);
            assertThat(event.profileId()).isEqualTo(owner);
        });
        assertThat(history.findByProfile(UUID.randomUUID(), new PageRequest(0, 2)).content()).isEmpty();
    }
}
