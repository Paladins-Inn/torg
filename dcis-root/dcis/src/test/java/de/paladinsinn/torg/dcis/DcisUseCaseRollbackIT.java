/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.FactionXpPersistencePort;
import de.paladinsinn.torg.dcis.domain.event.JudgeRoleLost;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

/**
 * The use cases run in one transaction each, decided by the suffix of the port ({@code Command}, {@code Login}; ADR-049):
 * a failure late in a use case rolls back everything it wrote before. The test proves it for the rating of a decision
 * point, which books the XP of several factions before it saves the decision point, and for the loss of the role
 * {@code JUDGE} when torg-security closes the profile of a judge, whose listener runs inside the transaction of the use
 * case (ADR-060, ADR-064).
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class, DcisUseCaseRollbackIT.FailingListener.class})
class DcisUseCaseRollbackIT {
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"));
    private static final AtomicBoolean LISTENER_FAILS = new AtomicBoolean();

    @Autowired
    private DecisionPointCommand decisionPoints;
    @Autowired
    private FactionCommand factions;
    @Autowired
    private FactionXpPersistencePort accounts;
    @Autowired
    private Clock clock;
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private AccountLifecycle lifecycle;
    @Autowired
    private UserProfileQuery profileQuery;
    @MockitoSpyBean
    private DecisionPointPersistencePort points;
    @Autowired
    private JdbcTemplate jdbc;

    private final List<UUID> factionIds = new ArrayList<>();
    private final List<UUID> decisionPointIds = new ArrayList<>();

    @TestConfiguration(proxyBeanMethods = false)
    static class FailingListener {
        @Bean
        Object failingJudgeRoleLostListener() {
            return new Object() {
                @EventListener
                void on(final JudgeRoleLost event) {
                    if (LISTENER_FAILS.get()) {
                        throw new IllegalStateException("The listener of the test fails.");
                    }
                }
            };
        }
    }

    // The context and the database are shared with the other tests: the test removes the factions and the decision
    // point that it wrote, because tests running later count the factions and the rows of the decision points.
    @AfterEach
    void tearDown() {
        LISTENER_FAILS.set(false);
        Mockito.reset(points);
        for (UUID point : decisionPointIds) {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", point);
            jdbc.update("DELETE FROM dcis_decision_point WHERE id = ?", point);
        }
        for (UUID faction : factionIds) {
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", faction);
            jdbc.update("DELETE FROM dcis_faction WHERE id = ?", faction);
        }
        decisionPointIds.clear();
        factionIds.clear();
    }

    private Faction faction() {
        Faction faction = factions.create(Faction.builder().slug("rb-" + UUID.randomUUID().toString().substring(0, 8))
                .name("Invented Rollback Order").description("Invented faction.").cosm("core-earth").build(), ORGA);
        factionIds.add(faction.getId());
        return faction;
    }

    @Test
    void aFailingSaveOfTheDecisionPointRollsBackAllXpBookingsOfTheRating() {
        Faction first = faction();
        Faction second = faction();
        OffsetDateTime now = OffsetDateTime.now(clock);
        DecisionPoint point = points.save(DecisionPoint.builder()
                .name("Invented Rollback Point").shortDescription("Invented.").longText("Invented text.")
                .earliestStart(now.minusDays(10)).target(now.minusDays(1))
                .faction(first.getSlug()).faction(second.getSlug()).build().asNew(clock),
                HistoryEntry.of(HistoryOwnerType.DECISION_POINT, UUID.randomUUID(), null, HistoryType.PUBLIC,
                        "Created", clock));
        decisionPointIds.add(point.getId());
        doThrow(new IllegalStateException("The save of the test fails.")).when(points).save(any(), any());

        assertThatThrownBy(() -> decisionPoints.rate(point.getId(),
                Map.of(first.getSlug(), 40, second.getSlug(), 25), null, null, ORGA))
                .isInstanceOf(IllegalStateException.class);

        assertThat(accounts.find(first.getId())).isEmpty();
        assertThat(accounts.find(second.getId())).isEmpty();
        Mockito.reset(points);
        assertThat(points.findById(point.getId())).get().extracting(DecisionPoint::isRated).isEqualTo(false);
    }

    @Test
    void aFailingJudgeRoleLostListenerRollsBackTheDeactivationOfTheProfile() {
        String user = "it-rollback-judge-" + UUID.randomUUID().toString().substring(0, 8);
        TestUserProfiles.TestUser judge = TestUserProfiles.signIn(login, user, "JUDGE");
        OperativeCaller owner = judge.caller("JUDGE");
        LISTENER_FAILS.set(true);

        assertThatThrownBy(() -> lifecycle.close(judge.profileId(), judge.securityCaller("judge")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("listener of the test");

        LISTENER_FAILS.set(false);
        assertThat(profileQuery.get(judge.profileId(), owner).isDeleted()).isFalse();
    }
}
