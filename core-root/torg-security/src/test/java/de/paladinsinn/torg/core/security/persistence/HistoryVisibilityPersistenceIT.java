/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The visibility of the history entries and the list of the public profiles against PostgreSQL (ADR-053, ADR-056,
 * ADR-064): the changeset of the column, the read by visibility and by the creator of private entries, the manual
 * entries, and the filter of the public profiles with the own profile. All data is synthetic.
 */
class HistoryVisibilityPersistenceIT extends SecurityPersistenceTestSupport {
    private static final PageRequest FIRST = new PageRequest(0, 20);

    @Autowired
    private ProfileHistoryPersistencePort history;
    @Autowired
    private UserProfilePersistencePort profiles;

    private UUID owner;
    private UUID creator;

    @BeforeEach
    void createProfiles() {
        UserProfile profile = newProfile("syn-owner");
        owner = profiles.save(profile, event(profile.getId(), ProfileHistoryType.CREATED)).getId();
        UserProfile other = newProfile("syn-creator");
        creator = profiles.save(other, event(other.getId(), ProfileHistoryType.CREATED)).getId();
        int second = 1;
        for (HistoryVisibility visibility : HistoryVisibility.values()) {
            history.append(new ProfileHistoryEvent(UUID.randomUUID(), owner, creator, ProfileHistoryType.NOTE,
                    "SYN " + visibility, now().plusSeconds(second++), visibility));
        }
        history.append(new ProfileHistoryEvent(UUID.randomUUID(), owner, owner, ProfileHistoryType.NOTE,
                "SYN own private", now().plusSeconds(second), HistoryVisibility.PRIVATE));
    }

    private List<String> data(final Page<ProfileHistoryEvent> page) {
        return page.content().stream().map(ProfileHistoryEvent::data).toList();
    }

    @Test
    void theEntriesKeepTheirVisibilityAndTheOldEntriesArePrivate() {
        jdbc.update("INSERT INTO torg_user_profile_history (id, user_profile_id, type, created) VALUES (?, ?, ?, ?)",
                UUID.randomUUID(), owner, "MODIFIED", java.sql.Timestamp.from(now().minusSeconds(60)));
        Page<ProfileHistoryEvent> all = history.findByProfile(owner, FIRST);
        assertThat(all.content()).filteredOn(event -> event.type() == ProfileHistoryType.MODIFIED).singleElement()
                .satisfies(event -> assertThat(event.visibility()).as("the default of the column")
                        .isEqualTo(HistoryVisibility.PRIVATE));
        assertThat(all.content()).filteredOn(event -> event.type() == ProfileHistoryType.CREATED).singleElement()
                .satisfies(event -> assertThat(event.visibility()).isEqualTo(HistoryVisibility.PUBLIC));
        assertThat(history.findByProfile(owner, EnumSet.allOf(HistoryVisibility.class), null, FIRST).totalElements())
                .isEqualTo(all.totalElements()).isEqualTo(6);
    }

    @Test
    void aReaderGetsTheVisibilitiesAndThePrivateEntriesItCreated() {
        assertThat(data(history.findByProfile(owner, EnumSet.of(HistoryVisibility.PUBLIC), null, FIRST)))
                .containsExactly("SYN PUBLIC", "SYN CREATED");
        assertThat(data(history.findByProfile(owner, EnumSet.of(HistoryVisibility.PUBLIC), creator, FIRST)))
                .containsExactly("SYN PRIVATE", "SYN PUBLIC", "SYN CREATED");
        assertThat(data(history.findByProfile(owner, EnumSet.noneOf(HistoryVisibility.class), creator, FIRST)))
                .containsExactly("SYN PRIVATE");
        assertThat(history.findByProfile(owner, EnumSet.noneOf(HistoryVisibility.class), null, FIRST).content())
                .isEmpty();
        assertThat(data(history.findByProfile(owner, EnumSet.of(HistoryVisibility.PUBLIC, HistoryVisibility.PRIVATE),
                null, FIRST))).containsExactly("SYN own private", "SYN PRIVATE", "SYN PUBLIC", "SYN CREATED");
    }

    @Test
    void theListOfThePublicProfilesKeepsTheOwnProfile() {
        UserProfile candidate = newProfile("syn-public").withDetails("SYN public", true, null, null, CLOCK);
        UserProfile visible = profiles.save(candidate, event(candidate.getId(), ProfileHistoryType.CREATED));
        UserProfileFilter wanted = new UserProfileFilter(null, "syn", false, false);

        assertThat(profiles.find(wanted.publicFor(null), FIRST).content()).extracting(UserProfile::getId)
                .containsExactly(visible.getId());
        assertThat(profiles.find(wanted.publicFor(owner), FIRST).content()).extracting(UserProfile::getId)
                .containsExactlyInAnyOrder(visible.getId(), owner);
        assertThat(profiles.find(wanted, FIRST).totalElements()).isEqualTo(3);
    }
}
