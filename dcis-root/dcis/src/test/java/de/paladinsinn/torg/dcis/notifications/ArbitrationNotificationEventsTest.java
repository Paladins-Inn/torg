/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.core.notifications.api.UserNotificationRequested;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationCreated;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationEvent;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeAssigned;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationWithoutJudge;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The listener of the arbitrations decides who gets a notification and publishes only
 * {@link UserNotificationRequested} with the id of the profile (ADR-055, ADR-060): it reads no address, no Discord
 * link, and no preferred channel of a party, a judge, or an admin.
 */
class ArbitrationNotificationEventsTest {
    private static final UUID ARBITRATION = UUID.randomUUID();

    private final List<Object> events = new ArrayList<>();
    private final ArbitrationPersistencePort arbitrations = Mockito.mock(ArbitrationPersistencePort.class);
    private final UserProfilePersistencePort profiles = Mockito.mock(UserProfilePersistencePort.class);
    private ArbitrationNotificationListener listener;

    @BeforeEach
    void setUp() {
        DcisNotificationProperties properties = new DcisNotificationProperties();
        properties.setTenant("syn-dcis");
        listener = new ArbitrationNotificationListener(arbitrations, profiles, events::add, properties);
    }

    private List<UserNotificationRequested> requests() {
        assertThat(events).allMatch(UserNotificationRequested.class::isInstance);
        return events.stream().map(UserNotificationRequested.class::cast).toList();
    }

    private static UserProfile admin(final boolean deleted) {
        UserProfile admin = UserProfile.newFor("https://sso.example.org", "syn-" + UUID.randomUUID(), "syn-admin",
                "Syn Admin", "syn-admin@example.org", Set.of(UserRole.ADMIN), Clock.systemUTC());
        return deleted ? admin.toBuilder().deleted(admin.getCreated()).build() : admin;
    }

    @Test
    void theCreatedAndTheConcludedEventsRequestOneNotificationPerParty() {
        UUID claimant = UUID.randomUUID();
        UUID respondent = UUID.randomUUID();
        Arbitration arbitration = Arbitration.builder().id(ARBITRATION)
                .name("Syn arbitration").subject(ArbitrationSubject.judge(ARBITRATION))
                .parties(List.of(ArbitrationParty.of(claimant, ArbitrationPartyRole.CLAIMANT),
                        ArbitrationParty.of(respondent, ArbitrationPartyRole.RESPONDENT))).build();
        when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.of(arbitration));

        listener.onCreated(new ArbitrationCreated(ARBITRATION));
        listener.onChanged(new ArbitrationEvent(DcisChange.CONCLUDED, arbitration, EventHistory.of(null, null)));

        assertThat(requests()).extracting(UserNotificationRequested::profileId)
                .containsExactly(claimant, respondent, claimant, respondent);
        assertThat(requests()).extracting(UserNotificationRequested::templateId).containsExactly(
                ArbitrationTemplates.CREATED, ArbitrationTemplates.CREATED, ArbitrationTemplates.CONCLUDED,
                ArbitrationTemplates.CONCLUDED);
        assertThat(requests()).allSatisfy(request -> {
            assertThat(request.tenant()).isEqualTo("syn-dcis");
            assertThat(request.reference()).isEqualTo("arbitration:" + ARBITRATION);
        });
        verifyNoInteractions(profiles);
    }

    @Test
    void theAssignmentRequestsANotificationOfTheJudge() {
        UUID judge = UUID.randomUUID();
        when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.of(Arbitration.builder().id(ARBITRATION)
                .name("Syn arbitration").subject(ArbitrationSubject.judge(ARBITRATION)).parties(List.of()).build()));

        listener.onJudgeAssigned(new ArbitrationJudgeAssigned(ARBITRATION, judge, true));

        assertThat(requests()).singleElement().satisfies(request -> {
            assertThat(request.profileId()).isEqualTo(judge);
            assertThat(request.templateId()).isEqualTo(ArbitrationTemplates.JUDGE_ASSIGNED);
        });
        verifyNoInteractions(profiles);
    }

    @Test
    void anArbitrationWithoutJudgeRequestsANotificationOfEveryActiveAdmin() {
        UserProfile active = admin(false);
        when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.of(Arbitration.builder().id(ARBITRATION)
                .name("Syn arbitration").subject(ArbitrationSubject.judge(ARBITRATION)).parties(List.of()).build()));
        when(profiles.findAll(any())).thenReturn(List.of(active, admin(true)));

        listener.onWithoutJudge(new ArbitrationWithoutJudge(ARBITRATION));

        assertThat(requests()).singleElement().satisfies(request -> {
            assertThat(request.profileId()).isEqualTo(active.getId());
            assertThat(request.templateId()).isEqualTo(ArbitrationTemplates.WITHOUT_JUDGE);
        });
    }
}
