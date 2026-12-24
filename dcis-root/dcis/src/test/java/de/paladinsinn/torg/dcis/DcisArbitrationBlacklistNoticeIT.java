/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A party puts the preceding judge of its active arbitration on its blacklist: the judge keeps the case, the history of
 * the arbitration notes the entry, and the query tells the page to show the toast (F48, ADR-060). The history entry
 * and the blacklist commit in one transaction. The test uses synthetic profiles that it removes afterwards.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DcisArbitrationBlacklistNoticeIT {
    private static final Clock CLOCK = Clock.systemUTC();

    @Autowired
    private ArbitrationPersistencePort arbitrations;
    @Autowired
    private UserProfilePersistencePort profiles;
    @Autowired
    private UserProfileCommand profileCommand;
    @Autowired
    private UserProfileQuery profileQuery;
    @Autowired
    private HistoryQuery historyQuery;
    @Autowired
    private JdbcTemplate jdbc;

    private final List<UUID> profileIds = new ArrayList<>();
    private final List<UUID> arbitrationIds = new ArrayList<>();

    @AfterEach
    void removeTestData() {
        for (UUID arbitration : arbitrationIds) {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", arbitration);
            jdbc.update("DELETE FROM dcis_arbitration WHERE id = ?", arbitration);
        }
        for (UUID profile : profileIds) {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ? OR creator_profile_id = ?", profile, profile);
            jdbc.update("DELETE FROM dcis_user_profile WHERE id = ?", profile);
        }
    }

    @Test
    void theBlacklistEntryOfThePresidingJudgeIsNotedInTheHistoryAndTheJudgeStays() {
        UserProfile judge = profile("judge", EnumSet.of(UserRole.HANDLER, UserRole.JUDGE), true);
        UserProfile claimant = profile("claimant", EnumSet.of(UserRole.HANDLER), false);
        UUID id = arbitration(claimant, judge);
        OperativeCaller caller = new OperativeCaller("u-" + claimant.getId(), Set.of("HANDLER"),
                claimant.getIssuer(), claimant.getSubject(), claimant.getId());

        profileCommand.update(claimant.getId(), new UserProfileChanges(claimant.getVersion(), claimant.getName(),
                false, Set.of(judge.getId()), null), null, caller);

        assertThat(arbitrations.findById(id).orElseThrow().getJudge()).isEqualTo(judge.getId());
        assertThat(jdbc.queryForList("SELECT data FROM history_entry WHERE owner_type = 'ARBITRATION' AND owner_id = ?"
                + " AND creator_profile_id = ?", String.class, id, claimant.getId()))
                .containsExactly("Party " + claimant.getId() + " put the preceding judge " + judge.getId()
                        + " on their own blacklist; the assignment stays");
        assertThat(profileQuery.arbitrationsKeepingJudge(claimant.getId(), Set.of(judge.getId()), caller))
                .containsExactly(id);
    }

    @Test
    void theBlacklistEntryIsPrivateSoOnlyThePartyAndTheManagersReadIt() {
        UserProfile judge = profile("judge", EnumSet.of(UserRole.HANDLER, UserRole.JUDGE), true);
        UserProfile claimant = profile("claimant", EnumSet.of(UserRole.HANDLER), false);
        UserProfile other = profile("other", EnumSet.of(UserRole.HANDLER), false);
        UUID id = arbitration(claimant, judge);
        OperativeCaller caller = new OperativeCaller("u-" + claimant.getId(), Set.of("HANDLER"),
                claimant.getIssuer(), claimant.getSubject(), claimant.getId());
        OperativeCaller otherCaller = new OperativeCaller("u-" + other.getId(), Set.of("HANDLER"),
                other.getIssuer(), other.getSubject(), other.getId());
        OperativeCaller admin = new OperativeCaller("u-admin", Set.of("ADMIN"), "iss", "sub-admin", null);

        profileCommand.update(claimant.getId(), new UserProfileChanges(claimant.getVersion(), claimant.getName(),
                false, Set.of(judge.getId()), null), null, caller);

        HistoryOwner owner = new HistoryOwner(HistoryOwnerType.ARBITRATION, id, null);
        assertThat(blacklistEntries(owner, caller)).hasSize(1);
        assertThat(blacklistEntries(owner, admin)).hasSize(1);
        assertThat(blacklistEntries(owner, otherCaller)).isEmpty();
        assertThat(blacklistEntries(owner, OperativeCaller.anonymous())).isEmpty();
    }

    private List<HistoryEntry> blacklistEntries(final HistoryOwner owner, final OperativeCaller reader) {
        return historyQuery.history(owner, null, false, new PageRequest(0, 50), reader).content().stream()
                .filter(entry -> entry.getData().startsWith("Party ")).toList();
    }

    @Test
    void aConcludedArbitrationAndAnotherPartyAreNotAffected() {
        UserProfile judge = profile("judge", EnumSet.of(UserRole.HANDLER, UserRole.JUDGE), true);
        UserProfile claimant = profile("claimant", EnumSet.of(UserRole.HANDLER), false);
        UserProfile stranger = profile("stranger", EnumSet.of(UserRole.HANDLER), false);
        UUID id = arbitration(claimant, judge);
        arbitrations.save(arbitrations.findById(id).orElseThrow().conclude("Syn judgment.", CLOCK),
                entry(id, "Concluded arbitration"));
        OperativeCaller caller = new OperativeCaller("u-" + stranger.getId(), Set.of("HANDLER"),
                stranger.getIssuer(), stranger.getSubject(), stranger.getId());
        OperativeCaller claimantCaller = new OperativeCaller("u-" + claimant.getId(), Set.of("HANDLER"),
                claimant.getIssuer(), claimant.getSubject(), claimant.getId());

        profileCommand.update(stranger.getId(), new UserProfileChanges(stranger.getVersion(), stranger.getName(),
                false, Set.of(judge.getId()), null), null, caller);
        profileCommand.update(claimant.getId(), new UserProfileChanges(claimant.getVersion(), claimant.getName(),
                false, Set.of(judge.getId()), null), null, claimantCaller);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_type = 'ARBITRATION'"
                + " AND owner_id = ? AND data LIKE 'Party %'", Integer.class, id)).isZero();
    }

    private UUID arbitration(final UserProfile claimant, final UserProfile judge) {
        UUID id = UUID.randomUUID();
        arbitrationIds.add(id);
        arbitrations.save(Arbitration.builder().id(id).created(OffsetDateTime.now(CLOCK))
                        .modified(OffsetDateTime.now(CLOCK)).name("Syn Arbitration")
                        .subject(ArbitrationSubject.debrief(UUID.randomUUID())).claim("Synthetic claim.")
                        .startedBy(claimant.getId()).judge(judge.getId()).judgeAssignedAt(OffsetDateTime.now(CLOCK))
                        .party(ArbitrationParty.of(claimant.getId(), ArbitrationPartyRole.CLAIMANT)).build(),
                entry(id, "Created arbitration"));
        return id;
    }

    private UserProfile profile(final String name, final Set<UserRole> roles, final boolean visible) {
        String unique = name + "-" + UUID.randomUUID();
        UserProfile created = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub-" + unique,
                "u-" + unique, "SYN " + name, null, roles, CLOCK).toBuilder().publiclyVisible(visible).build();
        UserProfile profile = profiles.save(created, HistoryEntry.of(HistoryOwnerType.USER_PROFILE, created.getId(),
                null, HistoryType.PUBLIC, "Created user profile", CLOCK));
        profileIds.add(profile.getId());
        return profile;
    }

    private static HistoryEntry entry(final UUID id, final String text) {
        return HistoryEntry.of(HistoryOwnerType.ARBITRATION, id, null, HistoryType.PUBLIC, text, CLOCK);
    }
}
