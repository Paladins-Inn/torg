/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.TestListKey;
import de.paladinsinn.torg.core.security.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileListChoice;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.ApiKey;
import de.paladinsinn.torg.core.security.domain.LinkCode;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.metamodel.EntityType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The persistence of the user profiles against PostgreSQL (ADR-064): the mapping validates against the changeset,
 * roles and attributes round-trip, credentials and contact data are stored encrypted (ADR-009), the filter and the
 * order of the list work, the unique keys hold, optimistic locking refuses stale saves, and the purge removes closed
 * profiles with everything that refers to them. All profiles are synthetic and generated in the test.
 */
class UserProfilePersistenceIT extends SecurityPersistenceTestSupport {
    private static final PageRequest FIRST = new PageRequest(0, 10);
    private static final String DISCORD_ID = "100000000000000001";

    @Autowired
    private UserProfilePersistencePort adapter;
    @Autowired
    private ApiKeyPersistencePort keys;
    @Autowired
    private LinkCodePersistencePort codes;
    @Autowired
    private ProfileHistoryPersistencePort history;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private UserProfile save(final UserProfile profile) {
        UserProfile stored = adapter.save(profile);
        history.append(event(profile.getId(), ProfileHistoryType.CREATED));
        return stored;
    }

    private String column(final String column, final UUID id) {
        return jdbc.queryForObject("SELECT " + column + " FROM torg_user_profile WHERE id = ?", String.class, id);
    }

    @Test
    void theEntitiesOfTheApplicationAndOfTorgSecurityAreMapped() {
        Set<String> entities = entityManagerFactory.getMetamodel().getEntities().stream()
                .map(EntityType::getName).collect(Collectors.toSet());

        assertThat(entities).containsExactlyInAnyOrder("SecurityProbeEntity", "SecurityValueEntity", "TorgUserProfileEntity",
                "TorgUserProfileHistoryEntity", "TorgLinkCodeEntity", "TorgApiKeyEntity", "TorgRevision");
        assertThat(adapter).isInstanceOf(JpaUserProfilePersistenceAdapter.class);
    }

    @Test
    void aProfileRoundTripsWithEncryptedCredentialsAndAttributes() {
        UserProfile profile = save(newProfile("syn-owner", "admin", "ROLE_EDITOR_syn").toBuilder()
                .email("owner@example.invalid").discordId(DISCORD_ID).discordIdDigest("d".repeat(64))
                .driveThruRpgApiKey("syn-drivethru-key").timeZone("Europe/Berlin").publiclyVisible(true)
                .attributes(Map.of("secret-note", "SYN secret", "faction", "SYN faction")).build());

        UserProfile loaded = adapter.findById(profile.getId()).orElseThrow();
        assertThat(loaded.getVersion()).isZero();
        assertThat(loaded.getCreated()).isEqualTo(profile.getCreated());
        assertThat(loaded.getModified()).isEqualTo(profile.getModified());
        assertThat(loaded.getIssuer()).isEqualTo(ISSUER);
        assertThat(loaded.getSubject()).isEqualTo("sub-syn-owner");
        assertThat(loaded.getUserName()).isEqualTo("syn-owner");
        assertThat(loaded.getName()).isEqualTo("SYN syn-owner");
        assertThat(loaded.getEmail()).isEqualTo("owner@example.invalid");
        assertThat(loaded.getDiscordId()).isEqualTo(DISCORD_ID);
        assertThat(loaded.getDiscordIdDigest()).isEqualTo("d".repeat(64));
        assertThat(loaded.getDriveThruRpgApiKey()).isEqualTo("syn-drivethru-key");
        assertThat(loaded.getTimeZone()).isEqualTo("Europe/Berlin");
        assertThat(loaded.isPubliclyVisible()).isTrue();
        assertThat(loaded.getRoles()).containsExactly("ROLE_EDITOR_syn", "admin");
        assertThat(loaded.getAttributes()).containsExactlyEntriesOf(
                new java.util.TreeMap<>(Map.of("faction", "SYN faction", "secret-note", "SYN secret")));
        assertThat(adapter.findByIdentity(ISSUER, "sub-syn-owner")).contains(loaded);
        assertThat(adapter.findByUserName("syn-owner")).contains(loaded);
        assertThat(adapter.findByUserName("SYN-OWNER")).as("compared exactly").isEmpty();
        assertThat(adapter.findByDiscordIdDigest(List.of("e".repeat(64), "d".repeat(64)))).contains(loaded);
        assertThat(adapter.findByDiscordIdDigest(List.of("e".repeat(64)))).isEmpty();
        assertThat(adapter.findByDiscordIdDigest(List.of())).isEmpty();
        // ADR-009: the columns hold the cipher text of the test key, never the plain values.
        assertThat(column("email", profile.getId())).startsWith("v1:test:").doesNotContain("owner@example.invalid");
        assertThat(column("discord_id", profile.getId())).startsWith("v1:test:").doesNotContain(DISCORD_ID);
        assertThat(column("drivethru_api_key", profile.getId())).startsWith("v1:test:")
                .doesNotContain("syn-drivethru-key");
        assertThat(jdbc.queryForObject("SELECT value FROM torg_user_profile_attribute WHERE user_profile_id = ?"
                + " AND name = 'secret-note'", String.class, profile.getId())).startsWith("v1:test:");
        assertThat(jdbc.queryForObject("SELECT value FROM torg_user_profile_attribute WHERE user_profile_id = ?"
                + " AND name = 'faction'", String.class, profile.getId())).isEqualTo("SYN faction");
        assertThat(history.findByProfile(profile.getId(), FIRST).content()).singleElement()
                .satisfies(event -> assertThat(event.type()).isEqualTo(ProfileHistoryType.CREATED));
    }

    @Test
    void anUpdateKeepsTheIdentityAndTheCipherTextOfUnchangedAttributes() {
        UserProfile stored = save(newProfile("syn-owner", "admin").toBuilder()
                .attributes(Map.of("secret-note", "SYN secret", "faction", "SYN faction")).build());
        String cipherText = jdbc.queryForObject("SELECT value FROM torg_user_profile_attribute"
                + " WHERE user_profile_id = ? AND name = 'secret-note'", String.class, stored.getId());

        UserProfile changed = adapter.save(stored.withRoles(Set.of("chief-editor"), CLOCK)
                .withDetails("SYN Renamed", true, "Europe/Paris", Map.of("secret-note", "SYN secret"), CLOCK)
                .lock(CLOCK).toBuilder().subject("sub-ignored").issuer("https://ignored.example.invalid").build());

        assertThat(changed.getRoles()).containsExactly("chief-editor");
        assertThat(changed.getName()).isEqualTo("SYN Renamed");
        assertThat(changed.getTimeZone()).isEqualTo("Europe/Paris");
        assertThat(changed.isLocked()).isTrue();
        assertThat(changed.getAttributes()).containsExactly(Map.entry("secret-note", "SYN secret"));
        assertThat(changed.getSubject()).as("the identity never changes").isEqualTo("sub-syn-owner");
        assertThat(changed.getIssuer()).isEqualTo(ISSUER);
        assertThat(changed.getCreated()).isEqualTo(stored.getCreated());
        assertThat(changed.getVersion()).isGreaterThan(stored.getVersion());
        assertThat(jdbc.queryForObject("SELECT value FROM torg_user_profile_attribute"
                + " WHERE user_profile_id = ? AND name = 'secret-note'", String.class, stored.getId()))
                .as("an unchanged encrypted attribute keeps its cipher text").isEqualTo(cipherText);

        UserProfile again = adapter.save(changed.withDetails("SYN Renamed", true, null,
                Map.of("secret-note", "SYN new secret"), CLOCK));
        assertThat(again.getAttributes()).containsExactly(Map.entry("secret-note", "SYN new secret"));
        assertThat(jdbc.queryForObject("SELECT value FROM torg_user_profile_attribute"
                + " WHERE user_profile_id = ? AND name = 'secret-note'", String.class, stored.getId()))
                .startsWith("v1:test:").isNotEqualTo(cipherText);
        assertThat(history.findByProfile(stored.getId(), FIRST).totalElements())
                .as("the history comes from the events of the use cases").isOne();
    }

    @Test
    void aStaleOrVanishedProfileIsRefused() {
        UserProfile stored = save(newProfile("syn-owner"));
        UserProfile changed = adapter.save(stored.withRetentionHold(true, CLOCK));

        assertThatThrownBy(() -> adapter.save(stored.withRetentionHold(false, CLOCK)))
                .isInstanceOf(ConcurrentChangeException.class);
        jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", stored.getId());
        assertThatThrownBy(() -> adapter.save(changed))
                .isInstanceOf(ConcurrentChangeException.class);
    }

    @Test
    void theListFiltersByRoleTextLockAndClosingAndOrdersByName() {
        UserProfile alpha = save(newProfile("syn-a", "admin").toBuilder().name("alpha").build());
        UserProfile beta = save(newProfile("syn-b").toBuilder().name("Beta 100%_x").build());
        UserProfile gamma = save(newProfile("syn-c", "admin").toBuilder().name("gamma").build().lock(CLOCK));
        UserProfile delta = save(newProfile("syn-d").toBuilder().name("Delta").build()
                .close(Period.ofYears(3), CLOCK));

        assertThat(adapter.find(UserProfileFilter.ACTIVE, FIRST).content()).containsExactly(alpha, beta);
        assertThat(adapter.find(new UserProfileFilter(null, null, true, true), FIRST).content())
                .containsExactly(alpha, beta, delta, gamma);
        assertThat(adapter.find(new UserProfileFilter("admin", null, true, false), FIRST).content())
                .containsExactly(alpha, gamma);
        assertThat(adapter.find(new UserProfileFilter(null, "SYN-B", false, false), FIRST).content())
                .as("the user name, ignoring the case").containsExactly(beta);
        assertThat(adapter.find(new UserProfileFilter(null, "ALPH", false, false), FIRST).content())
                .as("the name, ignoring the case").containsExactly(alpha);
        assertThat(adapter.find(new UserProfileFilter(null, "%_", false, false), FIRST).content())
                .as("wildcards are literal").containsExactly(beta);
        assertThat(adapter.find(new UserProfileFilter(null, "\\", false, false), FIRST).content()).isEmpty();
        Page<UserProfile> page = adapter.find(new UserProfileFilter(null, null, true, true), new PageRequest(1, 3));
        assertThat(page.content()).containsExactly(gamma);
        assertThat(page.totalElements()).isEqualTo(4);
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(3);
    }

    @Test
    void identityUserNameAndDiscordDigestAreUnique() {
        save(newProfile("syn-owner").toBuilder().discordIdDigest("d".repeat(64)).build());

        UserProfile sameUserName = UserProfile.newFor(UUID.randomUUID(), new UserProfile.Identity(ISSUER, "sub-x"),
                "syn-owner", null, null, Set.of(), null, CLOCK);
        assertThatThrownBy(() -> save(sameUserName)).isInstanceOf(DataIntegrityViolationException.class);
        UserProfile sameIdentity = UserProfile.newFor(UUID.randomUUID(),
                new UserProfile.Identity(ISSUER, "sub-syn-owner"), "syn-other", null, null, Set.of(), null, CLOCK);
        assertThatThrownBy(() -> save(sameIdentity)).isInstanceOf(DataIntegrityViolationException.class);
        UserProfile sameDigest = newProfile("syn-third").toBuilder().discordIdDigest("d".repeat(64)).build();
        assertThatThrownBy(() -> save(sameDigest)).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_user_profile", Integer.class)).isOne();
    }

    @Test
    void theRoleCheckIsRecordedWithoutChangingTheProfile() {
        UserProfile stored = save(newProfile("syn-owner", "admin"));
        Instant verified = now();

        adapter.recordRolesVerified(stored.getId(), verified);
        adapter.recordRolesVerified(UUID.randomUUID(), verified);

        UserProfile loaded = adapter.findById(stored.getId()).orElseThrow();
        assertThat(loaded.getRolesVerified()).isEqualTo(verified);
        assertThat(loaded.getVersion()).isEqualTo(stored.getVersion());
        assertThat(loaded.getModified()).isEqualTo(stored.getModified());
        assertThat(history.findByProfile(stored.getId(), FIRST).totalElements()).isOne();
    }

    @Test
    void thePurgeDeletesDueClosedProfilesWithEverythingThatRefersToThem() {
        Clock past = Clock.offset(CLOCK, Duration.ofDays(-4 * 365));
        UserProfile due = save(newProfile("syn-due").close(Period.ofYears(3), past));
        UserProfile held = save(newProfile("syn-held").close(Period.ofYears(3), past).withRetentionHold(true, CLOCK));
        UserProfile recent = save(newProfile("syn-recent").close(Period.ofYears(3), CLOCK));
        UserProfile open = save(newProfile("syn-open"));
        keys.create(ApiKey.builder().id(UUID.randomUUID()).ownerProfileId(due.getId()).prefix("torg_syn")
                .secretHash("1".repeat(64)).digestKeyId("test").expires(now().plusSeconds(60)).created(now())
                .modified(now()).rateLimit(ApiKey.UNLIMITED).build());
        codes.replace(new LinkCode("2".repeat(64), due.getId(), LinkCode.DISCORD, now().plusSeconds(60)));
        // An event of the open profile that the due profile caused, for example an admin change.
        history.append(ProfileHistoryEvent.of(UUID.randomUUID(), open.getId(), due.getId(), ProfileHistoryType.MODIFIED,
                null, CLOCK));

        assertThat(adapter.purge(now())).containsExactly(due.getId());

        assertThat(adapter.findById(due.getId())).isEmpty();
        assertThat(adapter.findById(held.getId())).isPresent();
        assertThat(adapter.findById(recent.getId())).isPresent();
        assertThat(adapter.findById(open.getId())).isPresent();
        assertThat(keys.findByOwner(due.getId())).isEmpty();
        assertThat(codes.find(List.of("2".repeat(64)), LinkCode.DISCORD)).isEmpty();
        assertThat(history.findByProfile(due.getId(), FIRST).totalElements()).isZero();
        assertThat(history.findByProfile(open.getId(), FIRST).content())
                .as("an event caused by a purged profile stays without its creator")
                .anySatisfy(event -> assertThat(event.type()).isEqualTo(ProfileHistoryType.MODIFIED))
                .allSatisfy(event -> assertThat(event.creatorProfileId()).isIn(open.getId(), null));
        assertThat(adapter.purge(now())).isEmpty();
    }

    @Test
    void theSinglePurgeLocksOnlyADueProfileAndDeletesItWithEverythingThatRefersToIt() {
        Clock past = Clock.offset(CLOCK, Duration.ofDays(-4 * 365));
        UserProfile due = save(newProfile("syn-due-one").close(Period.ofYears(3), past));
        UserProfile held = save(newProfile("syn-held-one").close(Period.ofYears(3), past).withRetentionHold(true, CLOCK));
        UserProfile recent = save(newProfile("syn-recent-one").close(Period.ofYears(3), CLOCK));
        codes.replace(new LinkCode("3".repeat(64), due.getId(), LinkCode.DISCORD, now().plusSeconds(60)));

        assertThat(adapter.findPurgeDue(now())).containsExactly(due.getId());
        assertThat(adapter.lockIfPurgeDue(held.getId(), now())).isFalse();
        assertThat(adapter.lockIfPurgeDue(recent.getId(), now())).isFalse();
        assertThat(adapter.lockIfPurgeDue(UUID.randomUUID(), now())).isFalse();
        assertThat(adapter.lockIfPurgeDue(due.getId(), now())).isTrue();

        assertThat(adapter.delete(due.getId())).isTrue();

        assertThat(adapter.findById(due.getId())).isEmpty();
        assertThat(codes.find(List.of("3".repeat(64)), LinkCode.DISCORD)).isEmpty();
        assertThat(adapter.delete(due.getId())).isFalse();
        assertThat(adapter.findPurgeDue(now())).isEmpty();
        assertThat(adapter.findById(held.getId())).isPresent();
    }

    @Test
    void aChangeGrowsTheVersionWritesNoEntryAndRefusesStaleSaves() {
        UserProfile stored = save(newProfile("syn-recorded"));

        UserProfile changed = adapter.save(stored.withRetentionHold(true, CLOCK));

        assertThat(changed.isRetentionHold()).isTrue();
        assertThat(changed.getVersion()).isGreaterThan(stored.getVersion());
        assertThat(history.findByProfile(stored.getId(), FIRST).totalElements())
                .as("the entry of the change comes from its event").isOne();
        assertThatThrownBy(() -> adapter.save(stored.withRetentionHold(false, CLOCK)))
                .isInstanceOf(ConcurrentChangeException.class);
    }

    private UserProfile team(final String name, final boolean visible, final String role, final String... teams) {
        UserProfile profile = save(newProfile("syn-" + name, role).toBuilder().name(name).publiclyVisible(visible).build());
        for (String team : teams) {
            jdbc.update("INSERT INTO security_value (owner_id, content) VALUES (?, ?)", profile.getId(), team);
        }
        return profile;
    }

    /** The additional key of the application (ADR-064): the database filters and sorts, and the filter of the viewer stays. */
    @Test
    void theListFiltersAndSortsByTheKeyOfTheApplication() {
        TestListKey key = new TestListKey();
        UserProfile beta = team("anna", true, "player", "a");
        UserProfile both = team("carl", true, "player", "a", "z");
        UserProfile alpha = team("Bert", true, "player", "z");
        UserProfile none = team("adam", true, "player");
        UserProfile otherRole = team("dora", true, "judge", "z");
        UserProfile unknown = team("emil", true, "player", "gone");
        UserProfile hidden = team("fritz", false, "player", "z");
        ProfileListChoice filter = new ProfileListChoice(key, "z", false, List.of());
        ProfileListChoice sort = new ProfileListChoice(key, null, true, List.of("z", "a"));

        assertThat(adapter.find(new UserProfileFilter(null, null, false, false, filter), FIRST).content())
                .as("by name, only with the role").containsExactly(alpha, both, hidden);
        Page<UserProfile> visible = adapter.find(new UserProfileFilter(null, null, false, false, filter).publicFor(null),
                FIRST);
        assertThat(visible.content()).containsExactly(alpha, both);
        assertThat(visible.totalElements()).as("the count reveals no hidden profile").isEqualTo(2);
        assertThat(adapter.find(new UserProfileFilter(null, null, false, false,
                new ProfileListChoice(key, "nobody", true, List.of("z", "a"))), FIRST).content()).isEmpty();

        List<UserProfile> sorted = List.of(alpha, both, hidden, beta, unknown, none, otherRole);
        assertThat(adapter.find(new UserProfileFilter(null, null, false, false, sort), FIRST).content())
                .as("the first label, the name, and nobody without a value before the others")
                .containsExactlyElementsOf(sorted);
        assertThat(IntStream.range(0, 4).mapToObj(page -> adapter.find(new UserProfileFilter(null, null, false, false, sort),
                new PageRequest(page, 2)).content()).flatMap(List::stream)).as("stable pages")
                .containsExactlyElementsOf(sorted);
        assertThat(adapter.find(new UserProfileFilter(null, null, false, false,
                new ProfileListChoice(key, null, true, List.of())), FIRST).content())
                .as("without labels only the existence of a value counts")
                .containsExactly(beta, alpha, both, unknown, hidden, none, otherRole);
    }
}
