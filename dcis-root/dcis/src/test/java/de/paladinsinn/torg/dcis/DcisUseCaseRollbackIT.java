/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.dcis.application.port.in.DecisionPointCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.Clock;
import java.time.OffsetDateTime;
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
 * {@code JUDGE}, whose listener runs inside the transaction of the use case.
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
    private UserProfileCommand profileCommand;
    @Autowired
    private UserProfileQuery profileQuery;
    @MockitoSpyBean
    private DecisionPointPersistencePort points;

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

    @AfterEach
    void tearDown() {
        LISTENER_FAILS.set(false);
        Mockito.reset(points);
    }

    private Faction faction() {
        return factions.create(Faction.builder().slug("rb-" + UUID.randomUUID().toString().substring(0, 8))
                .name("Invented Rollback Order").description("Invented faction.").cosm("core-earth").build(), ORGA);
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

        assertThatThrownBy(() -> profileCommand.delete(judge.profileId(), owner))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("listener of the test");

        LISTENER_FAILS.set(false);
        assertThat(profileQuery.get(judge.profileId(), owner).isDeleted()).isFalse();
    }
}
