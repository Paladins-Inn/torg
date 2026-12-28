/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.purge.ProfilePurgeJob;
import de.paladinsinn.torg.core.security.purge.ProfilePurgeSchedule;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeOwnerCommand;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The purge of a closed user profile in the DCIS (ADR-064) end to end on PostgreSQL: the purge of
 * {@code torg-security} runs the purge hook of the DCIS, which pseudonymizes the operatives of the profile (ADR-041) and
 * releases every other reference (ADR-053), and then deletes the profile; a profile on retention hold stays. The test
 * purges only its own synthetic profiles, so the shared test data stays as it is (ADR-050).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DcisProfilePurgeIT {
    private static final Clock CLOCK = Clock.systemUTC();
    private static final String FACTION = "delphi-council";
    private static final String FORMER_COPIES = "SELECT count(*) FROM dcis_user_profile WHERE id = ?";

    @Autowired
    private AccountLifecycle lifecycle;
    @Autowired
    private ProfilePurgeJob job;
    @Autowired
    private ObjectProvider<ProfilePurgeSchedule> schedule;
    @Autowired
    private UserProfilePersistencePort profiles;
    @Autowired
    private de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort sharedProfiles;
    @Autowired
    private OperativePersistencePort operatives;
    @Autowired
    private OperativeCommand command;
    @Autowired
    private OperativeOwnerCommand owners;
    @Autowired
    private ArbitrationPersistencePort arbitrations;
    @Autowired
    private HistoryPersistencePort history;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager transactions;

    private final List<UUID> profileIds = new ArrayList<>();
    private final List<UUID> operativeIds = new ArrayList<>();
    private final List<UUID> arbitrationIds = new ArrayList<>();
    private final List<Map<String, Object>> commanders = new ArrayList<>();

    @AfterEach
    void removeTestData() {
        for (Map<String, Object> commander : commanders) {
            jdbc.update("UPDATE " + commander.get("table") + " SET commander_profile_id = ? WHERE id = ?",
                    commander.get("commander"), commander.get("id"));
        }
        for (UUID arbitration : arbitrationIds) {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", arbitration);
            jdbc.update("DELETE FROM dcis_arbitration WHERE id = ?", arbitration);
        }
        for (UUID operative : operativeIds) {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", operative);
            jdbc.update("DELETE FROM dcis_operative WHERE id = ?", operative);
        }
        for (UUID profile : profileIds) {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ? OR creator_profile_id = ?", profile, profile);
            jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", profile);
            jdbc.update("DELETE FROM dcis_user_profile WHERE id = ?", profile);
        }
    }

    @Test
    void theScheduleIsOffInTheTestsAndTheJobIsWired() {
        assertThat(schedule.getIfAvailable()).isNull();
        assertThat(job).isNotNull();
    }

    @Test
    void theDcisDataOfAPurgedProfileIsPseudonymizedAndItsReferencesAreReleased() {
        UserProfile purged = profile("purged", EnumSet.of(UserRole.HANDLER, UserRole.COMMANDER, UserRole.JUDGE));
        UserProfile other = profile("other", EnumSet.of(UserRole.HANDLER));
        UserProfile held = profile("held", EnumSet.of(UserRole.HANDLER));
        due(purged.getId(), false);
        due(held.getId(), true);

        Operative operative = operatives.save(Operative.builder().faction(FACTION).owner(purged.getId())
                .name("Syn Purge Operative " + UUID.randomUUID()).cosm("core-earth")
                .description("Synthetic description").created(OffsetDateTime.now(CLOCK)).build());
        operativeIds.add(operative.getId());
        UUID arbitration = UUID.randomUUID();
        arbitrationIds.add(arbitration);
        arbitrations.save(Arbitration.builder().id(arbitration).created(OffsetDateTime.now(CLOCK))
                .modified(OffsetDateTime.now(CLOCK)).name("Syn Purge Arbitration")
                .subject(ArbitrationSubject.blocklistEntry(UUID.randomUUID(), purged.getId(), other.getId()))
                .claim("Synthetic claim.").startedBy(purged.getId()).judge(purged.getId())
                .judgeAssignedAt(OffsetDateTime.now(CLOCK))
                .party(ArbitrationParty.of(purged.getId(), ArbitrationPartyRole.CLAIMANT))
                .party(ArbitrationParty.of(other.getId(), ArbitrationPartyRole.RESPONDENT))
                .block(ArbitrationBlock.of(purged.getId(), other.getId(), purged.getId()))
                .block(ArbitrationBlock.of(other.getId(), held.getId(), purged.getId())).build());
        history.append(HistoryEntry.of(HistoryOwnerType.OPERATIVE, operative.getId(), purged.getId(),
                HistoryType.PRIVATE, "Synthetic note of the owner", CLOCK));
        history.append(HistoryEntry.of(HistoryOwnerType.ARBITRATION, arbitration, purged.getId(),
                HistoryType.PUBLIC, "Synthetic note of the judge", CLOCK));
        history.append(HistoryEntry.of(HistoryOwnerType.ARBITRATION, arbitration, other.getId(),
                HistoryType.PUBLIC, "Synthetic note of the other user", CLOCK));
        commander("dcis_briefing", purged.getId());
        commander("dcis_report", purged.getId());

        assertThat(lifecycle.findPurgeDue()).contains(purged.getId()).doesNotContain(held.getId(), other.getId());
        assertThat(lifecycle.purge(held.getId())).as("on retention hold").isFalse();
        assertThat(lifecycle.purge(purged.getId())).isTrue();

        assertThat(count("SELECT count(*) FROM torg_user_profile WHERE id = ?", purged.getId())).isZero();
        assertThat(count("SELECT count(*) FROM torg_user_profile WHERE id = ?", held.getId())).isOne();
        Operative pseudonymized = operatives.findById(operative.getId()).orElseThrow();
        assertThat(pseudonymized.getOwner()).isNull();
        assertThat(pseudonymized.isFrozen()).isTrue();
        assertThat(pseudonymized.getDescription()).isNull();
        // No table of the DCIS refers to the purged profile anymore.
        assertThat(count("SELECT count(*) FROM history_entry WHERE creator_profile_id = ?", purged.getId())).isZero();
        assertThat(jdbc.queryForList("SELECT data FROM history_entry WHERE owner_id IN (?, ?) AND creator_profile_id"
                + " IS NULL", String.class, operative.getId(), arbitration))
                .contains(HistoryEntry.PSEUDONYMIZED_DATA)
                .doesNotContain("Synthetic note of the owner", "Synthetic note of the judge");
        assertThat(count("SELECT count(*) FROM history_entry WHERE creator_profile_id = ?", other.getId()))
                .as("the entries of other users stay").isOne();
        for (Map<String, Object> commander : commanders) {
            assertThat(count("SELECT count(*) FROM " + commander.get("table") + " WHERE id = ?"
                    + " AND commander_profile_id IS NULL", commander.get("id"))).isOne();
        }
        Arbitration released = arbitrations.findById(arbitration).orElseThrow();
        assertThat(released.getStartedBy()).isNull();
        assertThat(released.getJudge()).isNull();
        assertThat(released.getJudgeAssignedAt()).isNull();
        assertThat(Stream.of(released.getSubject().first(), released.getSubject().second()).filter(Objects::nonNull))
                .containsExactly(other.getId());
        assertThat(released.getParties()).extracting(ArbitrationParty::getProfile).containsExactly(other.getId());
        assertThat(released.getBlocklist()).singleElement().satisfies(block -> {
            assertThat(block.addedBy()).isNull();
            assertThat(Set.of(block.first(), block.second())).containsExactlyInAnyOrder(other.getId(), held.getId());
        });
        assertThat(lifecycle.purge(purged.getId())).as("a second purge finds nothing").isFalse();
    }

    @Test
    void theFormerCopyOfAProfileGoesInTheTransactionOfItsPurge() {
        UserProfile purged = profile("former", EnumSet.of(UserRole.HANDLER));
        formerCopy(purged.getId(), null);
        due(purged.getId(), false);

        new TransactionTemplate(transactions).executeWithoutResult(transaction -> {
            transaction.setRollbackOnly();
            assertThat(lifecycle.purge(purged.getId())).isTrue();
        });
        assertThat(count(FORMER_COPIES, purged.getId())).as("a failed purge keeps the copy").isOne();
        assertThat(count("SELECT count(*) FROM torg_user_profile WHERE id = ?", purged.getId())).isOne();

        assertThat(lifecycle.purge(purged.getId())).isTrue();
        assertThat(count(FORMER_COPIES, purged.getId())).isZero();
    }

    @Test
    void theJobDeletesTheCopiesOfProfilesThatWerePurgedEarlier() {
        UUID purgedEarlier = UUID.randomUUID();
        UUID withoutClosing = UUID.randomUUID();
        UserProfile living = profile("living", EnumSet.of(UserRole.HANDLER));
        profileIds.addAll(List.of(purgedEarlier, withoutClosing));
        formerCopy(purgedEarlier, OffsetDateTime.now(CLOCK).minusYears(4));
        formerCopy(withoutClosing, null);
        formerCopy(living.getId(), OffsetDateTime.now(CLOCK).minusYears(4));

        job.purge();

        assertThat(count(FORMER_COPIES, purgedEarlier)).isZero();
        assertThat(count(FORMER_COPIES, withoutClosing)).as("nothing proves that this account is gone").isOne();
        assertThat(count(FORMER_COPIES, living.getId())).as("the restored account lives").isOne();
    }

    private void formerCopy(final UUID id, final OffsetDateTime closed) {
        jdbc.update("INSERT INTO dcis_user_profile (id, version, created, deleted, issuer, subject, user_name, name)"
                + " VALUES (?, 0, now(), ?, 'https://sso.example.invalid/realms/syn', ?, ?, 'SYN Former')", id, closed,
                "sub-former-" + id, "u-former-" + id);
    }

    /** Deleted before the closing, and assigned to another handler before the closing (ADR-041). */
    @Test
    void thePurgeIsCompleteAfterADeletionAndAfterAnAssignment() {
        UserProfile purged = profile("purged", EnumSet.of(UserRole.HANDLER));
        UserProfile other = profile("other", EnumSet.of(UserRole.HANDLER));
        OperativeCaller owner = new OperativeCaller("syn-purged", Set.of("HANDLER"), purged.getId());
        OperativeCaller judge = new OperativeCaller("syn-judge", Set.of("JUDGE"), other.getId());
        Operative active = operative(owner);
        Operative deleted = operative(owner);
        Operative assigned = operative(owner);
        command.pseudonymize(FACTION, deleted.getId(), owner);
        owners.assignOwner(FACTION, assigned.getId(), other.getId(), null, judge);
        due(purged.getId(), false);

        assertThat(lifecycle.purge(purged.getId())).isTrue();

        for (Operative own : List.of(active, deleted)) {
            Operative released = operatives.findById(own.getId()).orElseThrow();
            assertThat(released.getOwner()).isNull();
            assertThat(released.isFrozen()).isTrue();
        }
        Operative kept = operatives.findById(assigned.getId()).orElseThrow();
        assertThat(kept.getOwner()).isEqualTo(other.getId());
        assertThat(kept.getName()).as("the operative of the other handler stays").isEqualTo(assigned.getName());
        assertThat(kept.isRetired()).isFalse();
        assertThat(count("SELECT count(*) FROM history_entry WHERE creator_profile_id = ?", purged.getId())).isZero();
        for (Operative written : List.of(active, deleted, assigned)) {
            assertThat(texts(written)).as("the entries of the purged user, also on the operative of another handler")
                    .contains(HistoryEntry.PSEUDONYMIZED_DATA).doesNotContain("Note of the purged user");
        }
        // The UUID of the former owner stays and leads to nothing; the entry of the new owner names nobody.
        assertThat(texts(assigned)).contains("Changed owner: from " + purged.getId() + " to " + other.getId());
        assertThat(sharedProfiles.findById(purged.getId())).isEmpty();
        assertThat(jdbc.queryForList("SELECT data FROM torg_user_profile_history WHERE user_profile_id = ?", String.class,
                other.getId())).contains("Took over an operative: " + assigned.getId())
                .noneMatch(text -> text != null && text.contains(purged.getId().toString()));
        // Operatives without an owner are assigned again.
        assertThat(owners.assignOwner(FACTION, deleted.getId(), other.getId(), null, judge).getOwner())
                .isEqualTo(other.getId());
    }

    private Operative operative(final OperativeCaller owner) {
        Operative created = command.save(FACTION, Operative.newFor(FACTION, owner.profileId(), CLOCK).toBuilder()
                .name("Syn-" + UUID.randomUUID().toString().substring(0, 8)).description("Synthetic description")
                .build(), "Note of the purged user", owner);
        operativeIds.add(created.getId());
        return created;
    }

    private List<String> texts(final Operative operative) {
        return jdbc.queryForList("SELECT data FROM history_entry WHERE owner_id = ?", String.class, operative.getId());
    }

    private UserProfile profile(final String name, final Set<UserRole> roles) {
        String unique = name + "-" + UUID.randomUUID();
        UserProfile created = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub-" + unique,
                "u-" + unique, "SYN " + name, null, roles, CLOCK);
        UserProfile profile = SharedTestProfiles.store(sharedProfiles, profiles, created);
        profileIds.add(profile.getId());
        return profile;
    }

    /** Closes the profile four years ago, so its purge time has come. */
    private void due(final UUID profile, final boolean held) {
        jdbc.update("UPDATE torg_user_profile SET closed_at = now() - interval '4 years',"
                + " purge_after = now() - interval '1 year', retention_hold = ? WHERE id = ?", held, profile);
    }

    /** Makes the profile the commander of the first briefing or report of the test data; restored afterwards. */
    private void commander(final String table, final UUID profile) {
        Map<String, Object> row = jdbc.queryForMap("SELECT id, commander_profile_id AS commander FROM " + table
                + " ORDER BY id LIMIT 1");
        row.put("table", table);
        commanders.add(row);
        jdbc.update("UPDATE " + table + " SET commander_profile_id = ? WHERE id = ?", profile, row.get("id"));
    }

    private int count(final String sql, final Object... arguments) {
        Integer result = jdbc.queryForObject(sql, Integer.class, arguments);
        return result == null ? 0 : result;
    }
}
