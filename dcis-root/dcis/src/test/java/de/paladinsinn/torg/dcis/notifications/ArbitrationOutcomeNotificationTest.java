/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import de.paladinsinn.torg.core.notifications.api.UserNotificationRequested;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mockito;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * The listener of the arbitrations decides who is told that an arbitration is concluded or deleted (ADR-055,
 * ADR-060): only the claimants and the respondents, also when one of them did the change, and the preceding judge
 * only if an orga or an admin did it. The listener decides only who: it builds no destination.
 */
class ArbitrationOutcomeNotificationTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-0000000000d1");
    private static final UUID CLAIMANT = UUID.fromString("00000000-0000-4000-8000-0000000000d2");
    private static final UUID RESPONDENT = UUID.fromString("00000000-0000-4000-8000-0000000000d3");
    private static final UUID WITNESS = UUID.fromString("00000000-0000-4000-8000-0000000000d4");
    private static final UUID EXPERT = UUID.fromString("00000000-0000-4000-8000-0000000000d5");
    private static final UUID OTHER = UUID.fromString("00000000-0000-4000-8000-0000000000d6");
    private static final UUID JUDGE = UUID.fromString("00000000-0000-4000-8000-0000000000d7");
    private static final UUID ADMIN = UUID.fromString("00000000-0000-4000-8000-0000000000d8");
    private static final UUID ORGA = UUID.fromString("00000000-0000-4000-8000-0000000000d9");
    private static final UUID STRANGER = UUID.fromString("00000000-0000-4000-8000-0000000000da");
    private static final UUID UNKNOWN = UUID.fromString("00000000-0000-4000-8000-0000000000db");
    private static final Map<DcisChange, String> TEMPLATES = Map.of(
            DcisChange.CONCLUDED, ArbitrationTemplates.CONCLUDED, DcisChange.DELETED, ArbitrationTemplates.DELETED);

    private final List<Object> events = new ArrayList<>();
    private final ArbitrationPersistencePort arbitrations = Mockito.mock(ArbitrationPersistencePort.class);
    private final UserProfilePersistencePort profiles = Mockito.mock(UserProfilePersistencePort.class);
    private DcisNotificationProperties properties;
    private ArbitrationNotificationListener listener;
    private ListAppender<ILoggingEvent> logs;
    private Logger logger;

    @BeforeEach
    void setUp() {
        properties = new DcisNotificationProperties();
        properties.setTenant("syn-dcis");
        properties.setBaseUrl("https://dcis.example.org/");
        listener = new ArbitrationNotificationListener(arbitrations, profiles, events::add, properties);
        profile(ADMIN, UserRole.ADMIN);
        profile(ORGA, UserRole.ORGA);
        profile(JUDGE, UserRole.JUDGE);
        profile(CLAIMANT, UserRole.HANDLER);
        profile(RESPONDENT, UserRole.COMMANDER);
        profile(STRANGER, UserRole.HANDLER);
        logger = (Logger) LoggerFactory.getLogger(ArbitrationNotificationListener.class);
        logs = new ListAppender<>();
        logs.start();
        logger.addAppender(logs);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(logs);
    }

    private void profile(final UUID id, final UserRole... roles) {
        when(profiles.findById(id)).thenReturn(Optional.of(
                UserProfile.builder().id(id).name("Syn").roles(Set.of(roles)).blacklist(Set.of()).build()));
    }

    private static ArbitrationParty party(final UUID profile, final ArbitrationPartyRole role) {
        return ArbitrationParty.of(profile, role);
    }

    private static Arbitration arbitration(final UUID judge, final ArbitrationParty... parties) {
        return Arbitration.builder().id(ID).name("Syn arbitration").subject(ArbitrationSubject.judge(ID))
                .judge(judge).parties(List.of(parties)).build();
    }

    private static Arbitration usual(final UUID judge) {
        return arbitration(judge, party(CLAIMANT, ArbitrationPartyRole.CLAIMANT),
                party(RESPONDENT, ArbitrationPartyRole.RESPONDENT));
    }

    private static Arbitration allRoles() {
        return arbitration(JUDGE,
                party(WITNESS, ArbitrationPartyRole.WITNESS), party(CLAIMANT, ArbitrationPartyRole.CLAIMANT),
                party(EXPERT, ArbitrationPartyRole.EXPERT), party(RESPONDENT, ArbitrationPartyRole.RESPONDENT),
                party(OTHER, ArbitrationPartyRole.OTHER));
    }

    private void change(final DcisChange change, final Arbitration arbitration, final UUID actor) {
        listener.onChanged(new ArbitrationEvent(change, arbitration, EventHistory.of(actor, null)));
    }

    private List<UserNotificationRequested> requests() {
        assertThat(events).allMatch(UserNotificationRequested.class::isInstance);
        return events.stream().map(UserNotificationRequested.class::cast).toList();
    }

    private List<UUID> recipients() {
        return requests().stream().map(UserNotificationRequested::profileId).toList();
    }

    private Map<UUID, String> recipientsAndRoles() {
        return requests().stream().collect(Collectors.toMap(UserNotificationRequested::profileId, request ->
                request.model() instanceof ArbitrationTemplates.Concluded concluded ? concluded.role()
                        : ((ArbitrationTemplates.Deleted) request.model()).role()));
    }

    @ParameterizedTest
    @EnumSource(value = DcisChange.class, names = {"CONCLUDED", "DELETED"})
    void anAdminTellsThePartiesAndTheJudge(final DcisChange change) {
        change(change, usual(JUDGE), ADMIN);

        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT, JUDGE);
        assertThat(recipientsAndRoles()).containsEntry(CLAIMANT, "claimant").containsEntry(RESPONDENT, "respondent")
                .containsEntry(JUDGE, ArbitrationTemplates.ROLE_JUDGE);
        assertThat(requests()).allSatisfy(request -> {
            assertThat(request.templateId()).isEqualTo(TEMPLATES.get(change));
            assertThat(request.tenant()).isEqualTo("syn-dcis");
            assertThat(request.reference()).isEqualTo("arbitration:" + ID);
        });
        Mockito.verifyNoInteractions(arbitrations);
    }

    @ParameterizedTest
    @EnumSource(value = DcisChange.class, names = {"CONCLUDED", "DELETED"})
    void anOrgaTellsThePartiesAndTheJudge(final DcisChange change) {
        change(change, usual(JUDGE), ORGA);

        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT, JUDGE);
    }

    @ParameterizedTest
    @EnumSource(value = DcisChange.class, names = {"CONCLUDED", "DELETED"})
    void aJudgeWhoDidTheChangeIsNotTold(final DcisChange change) {
        change(change, usual(JUDGE), JUDGE);

        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT);
    }

    @ParameterizedTest
    @EnumSource(value = DcisChange.class, names = {"CONCLUDED", "DELETED"})
    void aJudgeWhoIsAlsoAdminIsNotToldOfHisOwnChange(final DcisChange change) {
        profile(JUDGE, UserRole.JUDGE, UserRole.ADMIN);

        change(change, usual(JUDGE), JUDGE);

        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT);
    }

    @ParameterizedTest
    @EnumSource(value = DcisChange.class, names = {"CONCLUDED", "DELETED"})
    void aPartyIsToldEvenIfItDidTheChangeButTheJudgeIsNot(final DcisChange change) {
        change(change, usual(JUDGE), CLAIMANT);
        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT);

        events.clear();
        change(change, usual(JUDGE), RESPONDENT);
        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT);
    }

    @ParameterizedTest
    @EnumSource(value = DcisChange.class, names = {"CONCLUDED", "DELETED"})
    void anotherUserOrNoActorTellsOnlyTheParties(final DcisChange change) {
        change(change, usual(JUDGE), STRANGER);
        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT);

        events.clear();
        change(change, usual(JUDGE), UNKNOWN);
        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT);

        events.clear();
        change(change, usual(JUDGE), null);
        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT);
    }

    @ParameterizedTest
    @EnumSource(value = DcisChange.class, names = {"CONCLUDED", "DELETED"})
    void withoutAJudgeOnlyThePartiesAreToldWhoeverActed(final DcisChange change) {
        change(change, usual(null), ADMIN);
        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT);

        events.clear();
        change(change, usual(null), null);
        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT);
    }

    @ParameterizedTest
    @EnumSource(value = DcisChange.class, names = {"CONCLUDED", "DELETED"})
    void onlyClaimantsAndRespondentsAreTold(final DcisChange change) {
        change(change, allRoles(), ADMIN);

        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT, JUDGE);

        events.clear();
        change(change, allRoles(), STRANGER);
        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT);
    }

    @ParameterizedTest
    @EnumSource(value = DcisChange.class, names = {"CONCLUDED", "DELETED"})
    void severalClaimantsAndRespondentsAreAllTold(final DcisChange change) {
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();
        Arbitration arbitration = arbitration(null, party(CLAIMANT, ArbitrationPartyRole.CLAIMANT),
                party(second, ArbitrationPartyRole.CLAIMANT), party(RESPONDENT, ArbitrationPartyRole.RESPONDENT),
                party(third, ArbitrationPartyRole.RESPONDENT));

        change(change, arbitration, ADMIN);

        assertThat(recipients()).containsExactly(CLAIMANT, second, RESPONDENT, third);
    }

    @ParameterizedTest
    @EnumSource(value = DcisChange.class, names = {"CONCLUDED", "DELETED"})
    void aProfileGetsOneNotificationWhateverItsRoles(final DcisChange change) {
        // The judge is also a claimant and is listed twice as a party: one message, with the role of the party.
        Arbitration arbitration = arbitration(CLAIMANT, party(CLAIMANT, ArbitrationPartyRole.CLAIMANT),
                party(CLAIMANT, ArbitrationPartyRole.RESPONDENT), party(RESPONDENT, ArbitrationPartyRole.RESPONDENT));

        change(change, arbitration, ADMIN);

        assertThat(recipients()).containsExactly(CLAIMANT, RESPONDENT);
        assertThat(recipientsAndRoles()).containsEntry(CLAIMANT, "claimant");
    }

    @Test
    void anArbitrationWithoutRecipientsRequestsNothing() {
        change(DcisChange.DELETED, arbitration(null), ADMIN);
        change(DcisChange.CONCLUDED, arbitration(JUDGE), JUDGE);
        change(DcisChange.CONCLUDED, arbitration(JUDGE), STRANGER);
        change(DcisChange.DELETED, arbitration(null, party(WITNESS, ArbitrationPartyRole.WITNESS),
                party(UUID.randomUUID(), null)), ADMIN);

        assertThat(events).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = DcisChange.class, names = {"CONCLUDED", "DELETED"}, mode = EnumSource.Mode.EXCLUDE)
    void everyOtherChangeIsNoConcernOfTheListener(final DcisChange change) {
        change(change, usual(JUDGE), ADMIN);

        assertThat(events).isEmpty();
    }

    @Test
    void theConcludedMessageLinksToTheArbitrationAndTheDeletedMessageDoesNot() {
        change(DcisChange.CONCLUDED, usual(JUDGE), ADMIN);
        change(DcisChange.DELETED, usual(JUDGE), ADMIN);

        assertThat(requests()).filteredOn(request -> request.model() instanceof ArbitrationTemplates.Concluded)
                .hasSize(3).allSatisfy(request -> {
                    var model = (ArbitrationTemplates.Concluded) request.model();
                    assertThat(model.name()).isEqualTo("Syn arbitration");
                    assertThat(model.link().url()).isEqualTo("https://dcis.example.org/arbitrations/" + ID);
                });
        assertThat(requests()).filteredOn(request -> request.model() instanceof ArbitrationTemplates.Deleted)
                .hasSize(3).allSatisfy(request ->
                        assertThat(((ArbitrationTemplates.Deleted) request.model()).name())
                                .isEqualTo("Syn arbitration"));
    }

    @Test
    void theConcludedMessageHasNoLinkWithoutABaseUrl() {
        properties.setBaseUrl("");

        change(DcisChange.CONCLUDED, usual(null), ADMIN);

        assertThat(requests()).allSatisfy(request ->
                assertThat(((ArbitrationTemplates.Concluded) request.model()).link()).isNull());
    }

    @Test
    void aFailureNeverReachesTheUseCaseAndLogsNoPersonalData() {
        ArbitrationNotificationListener failingListener = new ArbitrationNotificationListener(arbitrations, profiles,
                new ApplicationEventPublisherFailing(), properties);

        failingListener.onChanged(new ArbitrationEvent(DcisChange.DELETED, usual(JUDGE),
                EventHistory.of(ADMIN, null)));

        assertThat(logs.list).extracting(ILoggingEvent::getLevel).contains(Level.WARN);
        assertThat(logs.list).extracting(ILoggingEvent::getFormattedMessage)
                .anySatisfy(message -> assertThat(message).contains("failed").contains("IllegalStateException")
                        .contains(ID.toString()).doesNotContain("syn-secret"));
    }

    /** A publisher that fails with a message that carries personal data. */
    private static final class ApplicationEventPublisherFailing
            implements org.springframework.context.ApplicationEventPublisher {
        @Override
        public void publishEvent(final Object event) {
            throw new IllegalStateException("syn-secret@example.org");
        }
    }
}
