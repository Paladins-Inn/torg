/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.liquibase;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaUserProfilePersistenceAdapter;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The persistence of the user profiles against PostgreSQL (ADR-056): the mapping validates against the schema
 * changeset, roles and blacklist round-trip, the search follows the visibility, and the identity and the user name are
 * unique. All profiles are synthetic and generated in the test.
 */
class UserProfilePersistenceIT extends DcisPersistenceTestSupport {
    private static final Clock CLOCK = Clock.systemUTC();
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final PageRequest FIRST = new PageRequest(0, 10);

    @Autowired
    private JpaUserProfilePersistenceAdapter adapter;

    @BeforeEach
    void cleanUpProfiles() {
        jdbc.update("DELETE FROM dcis_user_profile");
    }

    /** A handler profile with the given roles; HANDLER is no fixed role, so the fixture adds it. */
    private static UserProfile profile(final String userName, final boolean visible, final UserRole... roles) {
        Set<UserRole> withHandler = java.util.EnumSet.of(UserRole.HANDLER, roles);
        return UserProfile.newFor(ISSUER, "sub-" + userName, userName, "SYN " + userName, null, withHandler, CLOCK)
                .toBuilder().publiclyVisible(visible).build();
    }

    private static HistoryEntry entry(final UserProfile profile) {
        return HistoryEntry.of(HistoryOwnerType.USER_PROFILE, profile.getId(), profile.getId(),
                HistoryType.PUBLIC, "Created user profile", CLOCK);
    }

    private UserProfile save(final UserProfile profile) {
        return adapter.save(profile, entry(profile));
    }

    @Test
    void aProfileRoundTripsWithRolesBlacklistAndHistory() {
        UserProfile blocked = save(profile("syn-blocked", true));
        UserProfile profile = save(profile("syn-owner", false, UserRole.COMMANDER)
                .withDetails("SYN Owner", true, Set.of(blocked.getId()), CLOCK).toBuilder()
                .email("owner@example.invalid").discordId("123").build());

        UserProfile loaded = adapter.findById(profile.getId()).orElseThrow();
        assertThat(loaded.getVersion()).isNotNull();
        assertThat(loaded.getIssuer()).isEqualTo(ISSUER);
        assertThat(loaded.getSubject()).isEqualTo("sub-syn-owner");
        assertThat(loaded.getUserName()).isEqualTo("syn-owner");
        assertThat(loaded.getName()).isEqualTo("SYN Owner");
        assertThat(loaded.getEmail()).isEqualTo("owner@example.invalid");
        assertThat(loaded.getDiscordId()).isEqualTo("123");
        assertThat(loaded.isPubliclyVisible()).isTrue();
        assertThat(loaded.getRoles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.COMMANDER);
        assertThat(loaded.getBlacklist()).containsExactly(blocked.getId());
        assertThat(adapter.findByIdentity(ISSUER, "sub-syn-owner")).contains(loaded);
        assertThat(adapter.findByUserName("syn-owner")).contains(loaded);
        // ADR-009: the columns hold the cipher text of the test key, never the plain values.
        assertThat(jdbc.queryForObject("SELECT email FROM dcis_user_profile WHERE id = ?", String.class,
                profile.getId())).startsWith("v1:test:").doesNotContain("owner@example.invalid");
        assertThat(jdbc.queryForObject("SELECT discord_id FROM dcis_user_profile WHERE id = ?", String.class,
                profile.getId())).startsWith("v1:test:").isNotEqualTo("123");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_type = 'USER_PROFILE'"
                + " AND owner_id = ?", Integer.class, profile.getId())).isEqualTo(1);
    }

    @Test
    void anUpdateKeepsTheIdentityAndReplacesRolesAndBlacklist() {
        UserProfile other = save(profile("syn-other", true));
        UserProfile stored = save(profile("syn-owner", false, UserRole.JUDGE)
                .withDetails("SYN Owner", false, Set.of(other.getId()), CLOCK));

        UserProfile changed = adapter.save(stored.withRoles(Set.of(UserRole.ORGA), CLOCK)
                .withDetails("SYN Renamed", true, Set.of(), CLOCK).delete(CLOCK)
                .toBuilder().subject("sub-ignored").build(), entry(stored));

        // HANDLER is no fixed role: the stored roles are exactly the new ones (ADR-056).
        assertThat(changed.getRoles()).containsExactly(UserRole.ORGA);
        assertThat(changed.getBlacklist()).isEmpty();
        assertThat(changed.getName()).isEqualTo("SYN Renamed");
        assertThat(changed.isDeleted()).isTrue();
        assertThat(changed.getSubject()).as("the identity never changes").isEqualTo("sub-syn-owner");
        assertThat(changed.getVersion()).isGreaterThan(stored.getVersion());
    }

    @Test
    void theSearchFollowsTheVisibilityAndTheRole() {
        UserProfile visible = save(profile("syn-a-visible", true, UserRole.COMMANDER));
        UserProfile hidden = save(profile("syn-b-hidden", false));
        UserProfile own = save(profile("syn-c-own", false, UserRole.COMMANDER));
        UserProfile deleted = save(profile("syn-d-deleted", true).delete(CLOCK));

        assertThat(adapter.find(new UserProfileSearch(null, false, null, null, false), FIRST).content())
                .containsExactly(visible);
        assertThat(adapter.find(new UserProfileSearch(null, false, ISSUER, "sub-syn-c-own", false), FIRST).content())
                .containsExactly(visible, own);
        assertThat(adapter.find(new UserProfileSearch(null, false, ISSUER, null, false), FIRST).content())
                .containsExactly(visible);
        assertThat(adapter.find(new UserProfileSearch(UserRole.COMMANDER, true, null, null, false), FIRST).content())
                .containsExactly(visible, own);
        assertThat(adapter.findAll(new UserProfileSearch(null, true, null, null, false)))
                .containsExactly(visible, hidden, own);
        Page<UserProfile> all = adapter.find(new UserProfileSearch(null, true, null, null, true), new PageRequest(0, 3));
        assertThat(all.content()).containsExactly(visible, hidden, own);
        assertThat(all.totalElements()).isEqualTo(4);
        assertThat(adapter.findAll(new UserProfileSearch(null, false, null, null, true)))
                .as("deactivated profiles only for the managers of every profile").containsExactly(visible);
        assertThat(adapter.findAllById(List.of(deleted.getId(), hidden.getId(), UUID.randomUUID())))
                .containsExactly(hidden, deleted);
        assertThat(adapter.findAllById(List.of())).isEmpty();
    }

    @Test
    void identityAndUserNameAreUnique() {
        save(profile("syn-owner", false));

        UserProfile sameUserName = UserProfile.newFor(ISSUER, "sub-other", "syn-owner", null, null, Set.of(), CLOCK);
        assertThatThrownBy(() -> save(sameUserName)).isInstanceOf(DataIntegrityViolationException.class);
        UserProfile sameIdentity = UserProfile.newFor(ISSUER, "sub-syn-owner", "syn-other", null, null, Set.of(),
                CLOCK);
        assertThatThrownBy(() -> save(sameIdentity)).isInstanceOf(DataIntegrityViolationException.class);
    }
}
