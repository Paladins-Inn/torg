/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import de.paladinsinn.torg.core.notifications.api.DeliveryPolicy;
import de.paladinsinn.torg.core.notifications.api.DiscordUserDestination;
import de.paladinsinn.torg.core.notifications.api.EmailDestination;
import de.paladinsinn.torg.core.notifications.api.NotificationRequest;
import de.paladinsinn.torg.core.notifications.api.NotificationRequested;
import de.paladinsinn.torg.core.notifications.api.UserNotificationRequested;
import de.paladinsinn.torg.core.notifications.service.UserNotificationListener;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationCreated;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeAssigned;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationWithoutJudge;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The adapter between the domain events of the arbitrations and the notification requests (ADR-055, ADR-060): the
 * recipients, the destinations, the model, and the logs without personal data.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ArbitrationNotificationListenerTest {
    private static final Clock CLOCK = Clock.systemUTC();
    private static final String EMAIL = "syn-person@example.org";
    private static final String DISCORD = "123456789012345678";
    private static final UUID ARBITRATION = UUID.randomUUID();

    @Mock
    private ArbitrationPersistencePort arbitrations;
    @Mock
    private UserProfilePersistencePort profiles;
    @Mock
    private ApplicationEventPublisher publisher;
    /** The Discord link of torg-security (ADR-064): the linked Discord ids of the profiles of the test. */
    @Mock
    private DiscordLink discord;
    private final Map<UUID, String> discordIds = new HashMap<>();
    /** The shared user profiles of torg-security (ADR-064) that the central listener reads (ADR-055). */
    @Mock
    private de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort sharedProfiles;
    private final Map<UUID, de.paladinsinn.torg.core.security.domain.UserProfile> shared = new HashMap<>();

    private DcisNotificationProperties properties;
    private ArbitrationNotificationListener listener;
    private ListAppender<ILoggingEvent> logs;
    private Logger logger;
    private Logger centralLogger;

    @BeforeEach
    void setUp() {
        properties = new DcisNotificationProperties();
        properties.setBaseUrl("https://dcis.example.org/");
        // The arbitration listener publishes the requests to users; the central listener of torg-notifications turns
        // them into the notification requests that the publisher mock records.
        UserNotificationListener central = new UserNotificationListener(new SharedProfileContacts(sharedProfiles),
                publisher, Locale.GERMAN);
        ApplicationEventPublisher bus = event -> {
            if (event instanceof UserNotificationRequested request) {
                central.onUserNotificationRequested(request);
            } else {
                publisher.publishEvent(event);
            }
        };
        listener = new ArbitrationNotificationListener(arbitrations, profiles, bus, properties);
        when(sharedProfiles.findById(any())).thenAnswer(call -> Optional.ofNullable(shared.get(call.getArgument(0))));
        logger = (Logger) LoggerFactory.getLogger(ArbitrationNotificationListener.class);
        logger.setLevel(Level.DEBUG);
        logs = new ListAppender<>();
        logs.start();
        logger.addAppender(logs);
        centralLogger = (Logger) LoggerFactory.getLogger(UserNotificationListener.class);
        centralLogger.setLevel(Level.DEBUG);
        centralLogger.addAppender(logs);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(logs);
        logger.setLevel(null);
        centralLogger.detachAppender(logs);
        centralLogger.setLevel(null);
    }

    private UserProfile profile(final String email, final String discordId, final boolean deleted) {
        UserProfile base = UserProfile.newFor("https://sso.example.org", "syn-" + UUID.randomUUID(), "syn-user",
                "SYN User", email, Set.of(UserRole.HANDLER), CLOCK);
        if (discordId != null) {
            discordIds.put(base.getId(), discordId);
        }
        shared.put(base.getId(), de.paladinsinn.torg.core.security.domain.UserProfile.builder().id(base.getId())
                .email(email).discordId(discordId).closedAt(deleted ? base.getCreated().toInstant() : null)
                .roles(Set.of()).attributes(Map.of()).build());
        return base.toBuilder().deleted(deleted ? base.getCreated() : null).build();
    }

    private Arbitration arbitration(final ArbitrationParty... parties) {
        return Arbitration.builder().id(ARBITRATION).name("Syn arbitration")
                .subject(ArbitrationSubject.judge(ARBITRATION)).parties(List.of(parties)).build();
    }

    private UserProfile known(final UserProfile profile) {
        when(profiles.findById(profile.getId())).thenReturn(Optional.of(profile));
        return profile;
    }

    private List<NotificationRequest> requests() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(publisher, org.mockito.Mockito.atLeast(0)).publishEvent(captor.capture());
        return captor.getAllValues().stream().map(NotificationRequested.class::cast)
                .map(NotificationRequested::request).toList();
    }

    @Test
    void theCreatedEventInformsEveryPartyWithItsRoleAndALink() {
        UserProfile claimant = known(profile(EMAIL, DISCORD, false));
        UserProfile witness = known(profile("syn-two@example.org", null, false));
        when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.of(arbitration(
                ArbitrationParty.of(claimant.getId(), ArbitrationPartyRole.CLAIMANT),
                ArbitrationParty.of(witness.getId(), ArbitrationPartyRole.WITNESS))));

        listener.onCreated(new ArbitrationCreated(ARBITRATION));

        List<NotificationRequest> sent = requests();
        assertThat(sent).hasSize(2).allSatisfy(request -> {
            assertThat(request.tenant()).isEqualTo("dcis");
            assertThat(request.templateId()).isEqualTo(ArbitrationTemplates.CREATED);
            assertThat(request.recipient().locale()).isEqualTo(Locale.GERMAN);
            assertThat(request.recipient().policy()).isEqualTo(DeliveryPolicy.IN_ORDER);
        });
        assertThat(sent).extracting(request -> (ArbitrationTemplates.Created) request.model())
                .extracting(ArbitrationTemplates.Created::role).containsExactlyInAnyOrder("claimant", "witness");
        ArbitrationTemplates.Created model = (ArbitrationTemplates.Created) sent.getFirst().model();
        assertThat(model.name()).isEqualTo("Syn arbitration");
        assertThat(model.link().url()).isEqualTo("https://dcis.example.org/arbitrations/" + ARBITRATION);
    }

    @Test
    void aRecipientGetsTheDiscordMessageFirstAndTheEmailAsFallback() {
        UserProfile both = known(profile(EMAIL, DISCORD, false));
        UserProfile mailOnly = known(profile(EMAIL, " ", false));
        UserProfile discordOnly = known(profile(null, DISCORD, false));
        Arbitration concluded = arbitration(
                ArbitrationParty.of(both.getId(), ArbitrationPartyRole.CLAIMANT),
                ArbitrationParty.of(mailOnly.getId(), ArbitrationPartyRole.RESPONDENT),
                ArbitrationParty.of(discordOnly.getId(), ArbitrationPartyRole.RESPONDENT));

        listener.onChanged(new ArbitrationEvent(DcisChange.CONCLUDED, concluded, EventHistory.of(null, null)));

        List<NotificationRequest> sent = requests();
        assertThat(sent).hasSize(3).allSatisfy(request ->
                assertThat(request.templateId()).isEqualTo(ArbitrationTemplates.CONCLUDED));
        var shapes = sent.stream().map(request -> request.recipient().destinations().stream()
                .map(destination -> destination.getClass().getSimpleName()).toList()).toList();
        assertThat(shapes).containsExactlyInAnyOrder(
                List.of(DiscordUserDestination.class.getSimpleName(), EmailDestination.class.getSimpleName()),
                List.of(EmailDestination.class.getSimpleName()),
                List.of(DiscordUserDestination.class.getSimpleName()));
    }

    @Test
    void theAssignedEventInformsTheNewJudgeAboutTheKindOfAssignment() {
        UserProfile judge = known(profile(EMAIL, null, false));
        when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.of(arbitration()));

        listener.onJudgeAssigned(new ArbitrationJudgeAssigned(ARBITRATION, judge.getId(), true));
        listener.onJudgeAssigned(new ArbitrationJudgeAssigned(ARBITRATION, judge.getId(), false));

        List<NotificationRequest> sent = requests();
        assertThat(sent).hasSize(2).allSatisfy(request ->
                assertThat(request.templateId()).isEqualTo(ArbitrationTemplates.JUDGE_ASSIGNED));
        assertThat(sent).extracting(request -> ((ArbitrationTemplates.JudgeAssigned) request.model()).automatic())
                .containsExactly(true, false);
    }

    @Test
    void theWithoutJudgeEventInformsEveryActiveAdmin() {
        UserProfile admin = profile(EMAIL, DISCORD, false);
        UserProfile retired = profile("syn-retired@example.org", null, true);
        when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.of(arbitration()));
        ArgumentCaptor<UserProfileSearch> search = ArgumentCaptor.forClass(UserProfileSearch.class);
        when(profiles.findAll(search.capture())).thenReturn(List.of(admin, retired));

        listener.onWithoutJudge(new ArbitrationWithoutJudge(ARBITRATION));

        assertThat(search.getValue().role()).isEqualTo(UserRole.ADMIN);
        assertThat(search.getValue().everyone()).isTrue();
        assertThat(search.getValue().includeDeleted()).isFalse();
        List<NotificationRequest> sent = requests();
        assertThat(sent).hasSize(1);
        assertThat(sent.getFirst().templateId()).isEqualTo(ArbitrationTemplates.WITHOUT_JUDGE);
        assertThat(sent.getFirst().model()).isInstanceOf(ArbitrationTemplates.WithoutJudge.class);
    }

    @Test
    void aMessageWithoutABaseUrlCarriesNoLink() {
        properties.setBaseUrl(" ");
        UserProfile party = known(profile(EMAIL, null, false));
        when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.of(arbitration(
                ArbitrationParty.of(party.getId(), null))));

        listener.onCreated(new ArbitrationCreated(ARBITRATION));

        ArbitrationTemplates.Created model = (ArbitrationTemplates.Created) requests().getFirst().model();
        assertThat(model.link()).isNull();
        assertThat(model.role()).isEqualTo("none");
    }

    @Test
    void aMissingBaseUrlCarriesNoLink() {
        properties.setBaseUrl(null);
        UserProfile judge = known(profile(EMAIL, null, false));
        when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.of(arbitration()));

        listener.onJudgeAssigned(new ArbitrationJudgeAssigned(ARBITRATION, judge.getId(), true));

        assertThat(((ArbitrationTemplates.JudgeAssigned) requests().getFirst().model()).link()).isNull();
    }

    @Test
    void profilesThatCannotBeNotifiedGetNothing() {
        UserProfile retired = known(profile(EMAIL, DISCORD, true));
        UserProfile withoutAddress = known(profile(null, null, false));
        UserProfile unusable = known(profile("syn\r\n@example.org", "not-a-snowflake", false));
        UUID unknown = UUID.randomUUID();
        when(profiles.findById(unknown)).thenReturn(Optional.empty());
        when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.of(arbitration(
                ArbitrationParty.of(retired.getId(), ArbitrationPartyRole.CLAIMANT),
                ArbitrationParty.of(withoutAddress.getId(), ArbitrationPartyRole.RESPONDENT),
                ArbitrationParty.of(unusable.getId(), ArbitrationPartyRole.WITNESS),
                ArbitrationParty.of(unknown, ArbitrationPartyRole.EXPERT))));

        listener.onCreated(new ArbitrationCreated(ARBITRATION));

        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void anUnknownArbitrationOrJudgeSendsNothing() {
        when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.empty());
        UUID judge = UUID.randomUUID();

        listener.onCreated(new ArbitrationCreated(ARBITRATION));
        listener.onChanged(new ArbitrationEvent(DcisChange.CONCLUDED, arbitration(),
                EventHistory.of(null, null)));
        listener.onWithoutJudge(new ArbitrationWithoutJudge(ARBITRATION));
        listener.onJudgeAssigned(new ArbitrationJudgeAssigned(ARBITRATION, judge, true));
        when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.of(arbitration()));
        when(profiles.findById(judge)).thenReturn(Optional.empty());
        listener.onJudgeAssigned(new ArbitrationJudgeAssigned(ARBITRATION, judge, true));

        verifyNoInteractions(publisher);
    }

    @Test
    void aFailureNeverReachesTheUseCaseAndLogsNoPersonalData() {
        when(arbitrations.findById(ARBITRATION)).thenThrow(new IllegalStateException(EMAIL + " " + DISCORD));

        listener.onCreated(new ArbitrationCreated(ARBITRATION));

        verifyNoInteractions(publisher);
        assertThat(logs.list).extracting(ILoggingEvent::getFormattedMessage)
                .anySatisfy(message -> assertThat(message).contains("failed").contains("IllegalStateException"));
        assertThat(logs.list).extracting(ILoggingEvent::getFormattedMessage)
                .noneSatisfy(message -> assertThat(message).contains(EMAIL).contains(DISCORD));
    }

    @Test
    void theLogsNameNeitherTheAddressNorTheDiscordId() {
        UserProfile party = known(profile(EMAIL, DISCORD, false));
        UserProfile nobody = known(profile(null, null, false));
        when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.of(arbitration(
                ArbitrationParty.of(party.getId(), ArbitrationPartyRole.CLAIMANT),
                ArbitrationParty.of(nobody.getId(), ArbitrationPartyRole.RESPONDENT))));

        listener.onCreated(new ArbitrationCreated(ARBITRATION));

        assertThat(logs.list).isNotEmpty().extracting(ILoggingEvent::getFormattedMessage)
                .noneSatisfy(message -> assertThat(message).contains(EMAIL).contains(DISCORD));
        assertThat(logs.list).extracting(ILoggingEvent::getFormattedMessage)
                .anySatisfy(message -> assertThat(message).contains("No notification"));
    }

    @Test
    void aPublisherFailureStaysInsideTheListener() {
        UserProfile party = known(profile(EMAIL, null, false));
        when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.of(arbitration(
                ArbitrationParty.of(party.getId(), ArbitrationPartyRole.CLAIMANT))));
        doThrow(new IllegalStateException("syn")).when(publisher).publishEvent(any(Object.class));

        listener.onCreated(new ArbitrationCreated(ARBITRATION));

        assertThat(logs.list).extracting(ILoggingEvent::getFormattedMessage)
                .anySatisfy(message -> assertThat(message).contains("failed"));
    }
}
