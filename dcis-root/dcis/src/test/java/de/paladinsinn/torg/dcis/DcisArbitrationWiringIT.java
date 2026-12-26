/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationAssignmentCommand;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationCommand;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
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
import org.springframework.aop.support.AopUtils;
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
 * The application context provides the use cases of the arbitrations with their persistence adapter (ADR-060): the
 * query and the command port are one service, the adapter is a transactional proxy, and a judge who loses the role
 * hands over every active arbitration end to end: the event of the user profiles, the listener, the automatic
 * assignment, and the save. The test uses the default context of the integration tests (ADR-050) with synthetic
 * profiles that it removes afterwards.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DcisArbitrationWiringIT {
    private static final Clock CLOCK = Clock.systemUTC();
    private static final OperativeCaller ADMIN = new OperativeCaller("syn-admin", Set.of("ADMIN"));
    /** The admin as caller of torg-security, which closes profiles (ADR-064). */
    private static final SecurityCaller SHARED_ADMIN = new SecurityCaller(null, "https://sso.example.invalid/realms/syn",
            "sub-syn-admin", Set.of("admin"));

    @Autowired
    private ArbitrationQuery query;
    @Autowired
    private ArbitrationCommand command;
    @Autowired
    private ArbitrationAssignmentCommand assignment;
    @Autowired
    private ArbitrationPersistencePort arbitrations;
    @Autowired
    private UserProfilePersistencePort profiles;
    @Autowired
    private de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort sharedProfiles;
    @Autowired
    private AccountLifecycle lifecycle;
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
            jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", profile);
        }
    }

    @Test
    void theUseCasesAndThePersistenceAdapterAreWired() {
        assertThat(query).isSameAs(command);
        assertThat(assignment).isNotNull();
        assertThat(AopUtils.isAopProxy(arbitrations)).isTrue();
        assertThat(query.search(de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter.active(),
                new de.paladinsinn.torg.dcis.application.port.PageRequest(0, 10), ADMIN).content()).isNotNull();
    }

    @Test
    void aJudgeWhoResignsHandsOverTheActiveArbitrationsToAnotherJudge() {
        UserProfile former = profile("former", EnumSet.of(UserRole.HANDLER, UserRole.JUDGE));
        profile("successor", EnumSet.of(UserRole.HANDLER, UserRole.JUDGE));
        UserProfile claimant = profile("claimant", EnumSet.of(UserRole.HANDLER));
        UUID id = UUID.randomUUID();
        arbitrationIds.add(id);
        arbitrations.save(Arbitration.builder().id(id).created(OffsetDateTime.now(CLOCK))
                        .modified(OffsetDateTime.now(CLOCK)).name("Syn Arbitration")
                        .subject(ArbitrationSubject.debrief(UUID.randomUUID())).claim("Synthetic claim.")
                        .startedBy(claimant.getId()).judge(former.getId()).judgeAssignedAt(OffsetDateTime.now(CLOCK))
                        .party(ArbitrationParty.of(claimant.getId(), ArbitrationPartyRole.CLAIMANT)).build(),
                entry(id, "Created arbitration"));

        // The former judge is deactivated: torg-security publishes the closing, the DCIS turns it into JudgeRoleLost,
        // and the listener reassigns (ADR-060, ADR-064).
        lifecycle.close(former.getId(), SHARED_ADMIN);

        Arbitration reassigned = arbitrations.findById(id).orElseThrow();
        assertThat(reassigned.getJudge()).isNotNull().isNotEqualTo(former.getId());
        assertThat(reassigned.getJudgeName()).isNotBlank();
        assertThat(reassigned.getJudgeAssignedAt()).isNotNull();
        assertThat(jdbc.queryForList("SELECT data FROM history_entry WHERE owner_type = 'ARBITRATION' AND owner_id = ?"
                + " ORDER BY created, data", String.class, id))
                .anyMatch(text -> text.startsWith("Removed preceding judge " + former.getId()))
                .anyMatch(text -> text.startsWith("Assigned preceding judge " + reassigned.getJudge()));
    }

    private UserProfile profile(final String name, final Set<UserRole> roles) {
        String unique = name + "-" + UUID.randomUUID();
        UserProfile created = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub-" + unique,
                "u-" + unique, "SYN " + name, null, roles, CLOCK);
        UserProfile profile = SharedTestProfiles.store(sharedProfiles, profiles, created);
        profileIds.add(profile.getId());
        return profile;
    }

    private static HistoryEntry entry(final UUID id, final String text) {
        return HistoryEntry.of(HistoryOwnerType.ARBITRATION, id, null, HistoryType.PUBLIC, text, CLOCK);
    }
}
