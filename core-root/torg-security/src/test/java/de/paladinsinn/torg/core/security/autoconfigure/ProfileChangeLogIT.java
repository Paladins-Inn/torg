/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.persistence.history.ChangeKind;
import de.paladinsinn.torg.core.persistence.history.ChangeLog;
import de.paladinsinn.torg.core.persistence.history.FieldChange;
import de.paladinsinn.torg.core.persistence.history.ObjectChange;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeLogPort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.persistence.SecurityPersistenceTestSupport;
import de.paladinsinn.torg.core.security.persistence.TorgUserProfileEntity;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.securitytest.SecurityPersistenceTestApplication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The change log of the user profiles (ADR-064, ADR-066): the history entries know the revision of their change, the
 * revision names the user who acted, contact data is never audited, and the purge leaves nothing. The configuration is the
 * one of {@link TorgSecurityAutoConfigurationIT}, so both share one context (ADR-050).
 */
@SpringBootTest(classes = {SecurityPersistenceTestApplication.class, SecurityPersistenceTestSupport.Containers.class},
        properties = {
            "spring.liquibase.change-log=classpath:db/changelog/security-persistence-test/master.yaml",
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.jpa.open-in-view=false",
            "torg.security.enabled=true",
            "torg.security.roles.fixed=admin,chief-editor",
            "torg.security.roles.scoped.editors=ROLE_EDITOR_",
            "torg.security.web.enabled=true",
            "torg.security.api.enabled=true",
            "torg.encryption.current-key=test",
            "torg.encryption.keys.test=AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=",
            "kp.sso.role-group-parent=torg-test"
        })
class ProfileChangeLogIT {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn-change-log";

    @Autowired
    private UserProfileCommand profiles;
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private AccountLifecycle accounts;
    @Autowired
    private ProfileHistoryPersistencePort history;
    @Autowired
    private UserProfilePersistencePort stored;
    @Autowired
    private ChangeLog changes;
    @Autowired
    private ProfileHistoryChangeQuery comparison;
    @Autowired
    private ProfileChangeLogPort visibility;
    @Autowired
    private JdbcTemplate jdbc;

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    private SecurityCaller user(final String name, final String... roles) {
        String subject = "sub-" + UUID.randomUUID();
        UUID id = login.signIn(new LoginIdentity(ISSUER, subject, subject, name, null, Set.of(roles), null))
                .profileId();
        return new SecurityCaller(id, ISSUER, subject, Set.of(roles));
    }

    private static void actAs(final SecurityCaller caller) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated("syn",
                null, List.of(new UserProfileAuthority(caller.profileId()))));
    }

    private ProfileHistoryEvent newestEntry(final UUID profile) {
        return history.findByProfile(profile, new PageRequest(0, 1)).content().getFirst();
    }

    private void change(final UUID profile, final String name, final SecurityCaller caller) {
        profiles.update(profile, new UserProfileChanges(null, name, false, null, null), caller);
    }

    private int count(final String sql, final Object... arguments) {
        return jdbc.queryForObject("SELECT count(*) FROM " + sql, Integer.class, arguments);
    }

    @Test
    void theEntryOfAChangeLeadsToTheValuesBeforeAndAfter() {
        SecurityCaller owner = user("SYN One", "admin");
        actAs(owner);

        change(owner.profileId(), "SYN Two", owner);

        ProfileHistoryEvent entry = newestEntry(owner.profileId());
        assertThat(entry.type()).isEqualTo(ProfileHistoryType.MODIFIED);
        ObjectChange change = changes.find(TorgUserProfileEntity.class, owner.profileId(), entry.revision())
                .orElseThrow();
        assertThat(change.revision().actor()).isEqualTo(owner.profileId());
        assertThat(change.fields()).containsExactly(new FieldChange("name", "SYN One", "SYN Two"));
    }

    @Test
    void aReaderOfTheEntryComparesTheValuesThatTheReaderSees() {
        SecurityCaller owner = user("SYN Before", "admin");
        actAs(owner);
        profiles.update(owner.profileId(), new UserProfileChanges(null, "SYN After", true, "Europe/Berlin", null), owner);
        UUID entry = newestEntry(owner.profileId()).id();

        ProfileChanges read = comparison.changes(owner.profileId(), entry, owner);

        assertThat(read.created()).isFalse();
        assertThat(read.previousKnown()).isTrue();
        assertThat(read.changes()).containsExactlyInAnyOrder(new ProfileChanges.Change("name", "SYN Before", "SYN After"),
                new ProfileChanges.Change("publiclyVisible", false, true),
                new ProfileChanges.Change("timeZone", "UTC", "Europe/Berlin"));
        assertThat(comparison.changes(owner.profileId(), entry, new SecurityCaller(UUID.randomUUID(), ISSUER, "sub-admin",
                Set.of("admin"))).changes()).hasSize(3);
    }

    @Test
    void theVisibilityComesFromTheLastStateBeforeARevisionOfAnotherObject() {
        SecurityCaller owner = user("SYN Visible", "admin");
        SecurityCaller other = user("SYN Elsewhere", "admin");
        long hidden = newestEntry(other.profileId()).revision();
        profiles.update(owner.profileId(), new UserProfileChanges(null, "SYN Visible", true, null, null), owner);
        change(other.profileId(), "SYN Elsewhere Two", other);
        long visible = newestEntry(other.profileId()).revision();

        assertThat(visibility.find(owner.profileId(), visible)).as("another object changed").isEmpty();
        assertThat(visibility.wasPubliclyVisible(owner.profileId(), hidden)).isFalse();
        assertThat(visibility.wasPubliclyVisible(owner.profileId(), visible)).isTrue();
        assertThat(visibility.wasPubliclyVisible(UUID.randomUUID(), visible)).as("unknown").isFalse();
    }

    @Test
    void theEntryOfTheCreationHasOnlyValuesAfter() {
        SecurityCaller owner = user("SYN New", "admin", "chief-editor");

        ObjectChange change = changes.find(TorgUserProfileEntity.class, owner.profileId(),
                newestEntry(owner.profileId()).revision()).orElseThrow();

        assertThat(change.revision().kind()).isEqualTo(ChangeKind.CREATED);
        assertThat(change.fields()).contains(new FieldChange("name", null, "SYN New"),
                new FieldChange("roles", null, List.of("admin", "chief-editor")));
        assertThat(change.fields()).extracting(FieldChange::oldValue).containsOnlyNulls();
        ProfileChanges read = comparison.changes(owner.profileId(), newestEntry(owner.profileId()).id(), owner);
        assertThat(read.created()).isTrue();
        assertThat(read.changes()).extracting(ProfileChanges.Change::before).containsOnlyNulls();
    }

    @Test
    void contactDataIsNeverInTheChangeLog() {
        SecurityCaller owner = user("SYN Mail", "admin");
        int revisions = count("torg_revision");

        stored.save(stored.findById(owner.profileId()).orElseThrow().toBuilder().email("syn@example.invalid").build());

        assertThat(count("torg_user_profile WHERE email IS NOT NULL AND id = ?", owner.profileId())).isEqualTo(1);
        assertThat(count("torg_revision")).as("nothing audited changed").isEqualTo(revisions);
        assertThat(jdbc.queryForList("SELECT column_name FROM information_schema.columns"
                + " WHERE table_name = 'torg_user_profile_aud'", String.class))
                .contains("user_name", "locked").doesNotContain("email", "discord_id", "discord_id_digest",
                        "drivethru_api_key", "issuer", "subject", "version", "modified", "roles_verified");
    }

    @Test
    void thePurgeLeavesNoFormerValueAndNoActor() {
        SecurityCaller purged = user("SYN Purged", "admin");
        SecurityCaller other = user("SYN Other", "admin");
        actAs(purged);
        change(purged.profileId(), "SYN Purged Two", purged);
        change(other.profileId(), "SYN Renamed", purged);
        long revision = newestEntry(other.profileId()).revision();
        assertThat(count("torg_user_profile_aud WHERE id = ?", purged.profileId())).isEqualTo(2);
        assertThat(count("torg_revision WHERE actor_profile_id = ?", purged.profileId())).isEqualTo(2);
        SecurityContextHolder.clearContext();
        jdbc.update("UPDATE torg_user_profile SET closed_at = now() - interval '4 years',"
                + " purge_after = now() - interval '1 year' WHERE id = ?", purged.profileId());

        assertThat(accounts.purge(purged.profileId())).isTrue();

        assertThat(count("torg_user_profile_aud WHERE id = ?", purged.profileId())).isZero();
        assertThat(count("torg_user_profile_role_aud WHERE user_profile_id = ?", purged.profileId())).isZero();
        assertThat(count("torg_revision WHERE actor_profile_id = ?", purged.profileId())).isZero();
        assertThat(count("torg_user_profile_aud WHERE name LIKE 'SYN Purged%'")).isZero();
        assertThat(changes.find(TorgUserProfileEntity.class, other.profileId(), revision).orElseThrow().fields())
                .as("the change of the other profile stays")
                .containsExactly(new FieldChange("name", "SYN Other", "SYN Renamed"));
    }
}
