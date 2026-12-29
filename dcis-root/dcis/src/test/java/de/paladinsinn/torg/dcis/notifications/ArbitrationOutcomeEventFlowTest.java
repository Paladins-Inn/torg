/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.core.notifications.api.UserNotificationRequested;
import de.paladinsinn.torg.dcis.api.events.SpringDcisEventAdapter;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationShown;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.service.ArbitrationAssignmentService;
import de.paladinsinn.torg.dcis.application.service.ArbitrationService;
import de.paladinsinn.torg.dcis.application.service.ArbitrationSubjects;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationEvent;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPolicy;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * The event flow from the use cases of the arbitrations to the notification requests (ADR-055, ADR-060): the use case
 * {@link ArbitrationService} publishes {@link ArbitrationEvent} through the Spring adapter, the listener turns the
 * events {@code CONCLUDED} and {@code DELETED} into one {@link UserNotificationRequested} per recipient, and nothing
 * else notifies. The old event {@code ArbitrationConcluded} no longer exists, so no case notifies twice.
 */
class ArbitrationOutcomeEventFlowTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-27T10:15:30Z"), ZoneOffset.UTC);
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-0000000000e1");
    private static final UUID CLAIMANT = UUID.fromString("00000000-0000-4000-8000-0000000000e2");
    private static final UUID RESPONDENT = UUID.fromString("00000000-0000-4000-8000-0000000000e3");
    private static final UUID JUDGE = UUID.fromString("00000000-0000-4000-8000-0000000000e4");
    private static final UUID ADMIN = UUID.fromString("00000000-0000-4000-8000-0000000000e5");
    private static final OperativeCaller JUDGE_CALLER = new OperativeCaller("syn-judge", Set.of("JUDGE"), JUDGE);
    private static final OperativeCaller ADMIN_CALLER = new OperativeCaller("syn-admin", Set.of("ADMIN"), ADMIN);

    private final Map<UUID, Arbitration> store = new HashMap<>();
    private final List<Object> published = new ArrayList<>();
    private ArbitrationService service;

    @BeforeEach
    void setUp() {
        ArbitrationPersistencePort persistence = Mockito.mock(ArbitrationPersistencePort.class);
        UserProfilePersistencePort profiles = Mockito.mock(UserProfilePersistencePort.class);
        when(persistence.findById(any())).thenAnswer(call -> Optional.ofNullable(store.get(call.getArgument(0))));
        when(persistence.save(any())).thenAnswer(call -> {
            Arbitration saved = call.getArgument(0);
            store.put(saved.getId(), saved);
            return saved;
        });
        // The directory knows the admin as an admin; everybody else, the judge included, holds the role JUDGE.
        when(profiles.findById(any())).thenAnswer(call -> Optional.of(UserProfile.builder().id(call.getArgument(0))
                .name("Syn").roles(Set.of(ADMIN.equals(call.getArgument(0)) ? UserRole.ADMIN : UserRole.JUDGE))
                .blacklist(Set.of()).build()));
        DcisNotificationProperties properties = new DcisNotificationProperties();
        properties.setBaseUrl("https://dcis.example.org");
        ArbitrationNotificationListener listener = new ArbitrationNotificationListener(persistence, profiles,
                published::add, properties);
        // The adapter of the module publishes every event of the use cases as a Spring event; the bus hands the
        // events of the arbitrations to the listener, like the Spring event multicaster does.
        ApplicationEventPublisher bus = event -> {
            if (event instanceof ArbitrationEvent arbitrationEvent) {
                listener.onChanged(arbitrationEvent);
            }
        };
        service = new ArbitrationService(persistence, profiles, Mockito.mock(ArbitrationSubjects.class),
                Mockito.mock(ArbitrationAssignmentService.class), new ArbitrationPolicy(),
                new SpringDcisEventAdapter(bus), CLOCK);
        OffsetDateTime now = OffsetDateTime.now(CLOCK);
        store.put(ID, Arbitration.builder().id(ID).version(2).name("Syn arbitration")
                .subject(ArbitrationSubject.report(UUID.randomUUID())).claim("Syn claim").judge(JUDGE)
                .judgeAssignedAt(now.minusDays(3)).startedBy(CLAIMANT)
                .party(ArbitrationParty.of(CLAIMANT, ArbitrationPartyRole.CLAIMANT))
                .party(ArbitrationParty.of(RESPONDENT, ArbitrationPartyRole.RESPONDENT))
                .created(now.minusDays(3)).modified(now.minusDays(3)).build());
    }

    /** What the page shows of the stored arbitration. */
    private ArbitrationShown shown() {
        Arbitration present = store.get(ID);
        return new ArbitrationShown(present.getClaim(), present.partyIds(), present.getJudgment());
    }

    private List<UUID> recipients() {
        return published.stream().map(UserNotificationRequested.class::cast).map(UserNotificationRequested::profileId)
                .toList();
    }

    @Test
    void theJudgmentOfTheJudgeInformsOnlyThePartiesAndOnlyTheFirstTime() {
        service.conclude(ID, "Syn judgment", shown(), null, JUDGE_CALLER);

        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT);
        assertThat(published).allSatisfy(event ->
                assertThat(((UserNotificationRequested) event).templateId()).isEqualTo(ArbitrationTemplates.CONCLUDED));

        published.clear();
        service.conclude(ID, "Syn corrected judgment", shown(), null, JUDGE_CALLER);

        assertThat(published).isEmpty();
    }

    @Test
    void theJudgmentOfAnAdminInformsThePartiesAndTheJudge() {
        // The judge learns about a judgment of an admin, but not about the own judgment (see the test above).
        service.conclude(ID, "Syn judgment", shown(), null, ADMIN_CALLER);

        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT, JUDGE);
    }

    @Test
    void theDeletionByAnAdminInformsThePartiesAndTheJudgeAndOnlyOnce() {
        service.delete(ID, ADMIN_CALLER);

        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT, JUDGE);
        assertThat(published).allSatisfy(event ->
                assertThat(((UserNotificationRequested) event).templateId()).isEqualTo(ArbitrationTemplates.DELETED));
        assertThat(published).extracting(event -> ((UserNotificationRequested) event).model())
                .allSatisfy(model -> assertThat(model).isInstanceOf(ArbitrationTemplates.Deleted.class));

        published.clear();
        service.delete(ID, ADMIN_CALLER);

        assertThat(published).isEmpty();
    }

    @Test
    void aRestorationInformsNobody() {
        service.delete(ID, ADMIN_CALLER);
        published.clear();

        service.restore(ID, ADMIN_CALLER);

        assertThat(published).isEmpty();
    }
}
