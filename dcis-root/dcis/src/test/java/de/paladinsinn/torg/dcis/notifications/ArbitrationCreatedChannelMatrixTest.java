/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import de.paladinsinn.torg.core.notifications.api.DeliveryPolicy;
import de.paladinsinn.torg.core.notifications.api.Destination;
import de.paladinsinn.torg.core.notifications.api.DiscordUserDestination;
import de.paladinsinn.torg.core.notifications.api.EmailDestination;
import de.paladinsinn.torg.core.notifications.api.NotificationRequest;
import de.paladinsinn.torg.core.notifications.api.NotificationRequested;
import de.paladinsinn.torg.core.notifications.api.UserNotificationRequested;
import de.paladinsinn.torg.core.notifications.service.UserNotificationListener;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.NotificationChannelPreference;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationCreated;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * A new arbitration notifies every party once, on the channel of its preference (ADR-055, ADR-060): every combination
 * of the preferred notification channel (Discord, email, none), a linked Discord account, and a stored email address.
 * The arbitration listener publishes one request per party; the central listener of {@code torg-notifications} with
 * the contacts of the shared profiles decides the destinations. A party without an address gets nothing, and the log
 * says so without personal data.
 */
class ArbitrationCreatedChannelMatrixTest {
    private static final UUID ARBITRATION = UUID.randomUUID();
    /** The Discord ids of the parties are this number plus a counter. */
    private static final long DISCORD_BASE = 100_000_000_000_000_000L;
    private static final Instant NOW = Instant.parse("2026-12-27T10:00:00Z");

    private final Map<UUID, UserProfile> shared = new HashMap<>();
    private final Map<UUID, String> expectedFirst = new HashMap<>();
    private final Map<Destination, UUID> owners = new HashMap<>();
    private final List<NotificationRequest> sent = new ArrayList<>();
    private final ArbitrationPersistencePort arbitrations = Mockito.mock(ArbitrationPersistencePort.class);
    private final UserProfilePersistencePort sharedProfiles = Mockito.mock(UserProfilePersistencePort.class);
    private ArbitrationNotificationListener listener;
    private ListAppender<ILoggingEvent> logs;
    private Logger centralLogger;

    @BeforeEach
    void setUp() {
        UserNotificationListener central = new UserNotificationListener(new SharedProfileContacts(sharedProfiles),
                event -> sent.add(((NotificationRequested) event).request()), Locale.ENGLISH);
        ApplicationEventPublisher bus = event -> central.onUserNotificationRequested(
                (UserNotificationRequested) event);
        listener = new ArbitrationNotificationListener(arbitrations,
                Mockito.mock(de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort.class), bus,
                new DcisNotificationProperties());
        when(sharedProfiles.findById(any())).thenAnswer(call -> Optional.ofNullable(shared.get(call.getArgument(0))));
        centralLogger = (Logger) LoggerFactory.getLogger(UserNotificationListener.class);
        logs = new ListAppender<>();
        logs.start();
        centralLogger.addAppender(logs);
    }

    @AfterEach
    void tearDown() {
        centralLogger.detachAppender(logs);
    }

    /** Stores a party with the given data and remembers the channel that its notification must try first. */
    private UUID party(final NotificationChannelPreference preference, final boolean discord, final boolean email) {
        UUID id = UUID.randomUUID();
        String address = "syn-" + id + "@example.org";
        String discordId = String.valueOf(DISCORD_BASE + shared.size());
        owners.put(EmailDestination.of(address), id);
        owners.put(new DiscordUserDestination(discordId), id);
        shared.put(id, UserProfile.builder().id(id).created(NOW).modified(NOW).issuer("https://sso.example.org")
                .subject("syn-" + id).userName("syn-" + id).name("Syn").email(email ? address : null)
                .discordId(discord ? discordId : null).preferredNotificationChannel(preference).roles(Set.of())
                .attributes(Map.of()).build());
        boolean emailFirst = preference == NotificationChannelPreference.EMAIL ? email : !discord && email;
        if (discord || email) {
            expectedFirst.put(id, emailFirst ? EmailDestination.class.getSimpleName()
                    : DiscordUserDestination.class.getSimpleName());
        }
        return id;
    }

    @Test
    void everyPartyGetsExactlyOneNotificationOnTheChannelOfItsPreference() {
        List<ArbitrationParty> parties = new ArrayList<>();
        List<NotificationChannelPreference> preferences = new ArrayList<>(
                Arrays.asList(NotificationChannelPreference.values()));
        preferences.add(null);
        for (NotificationChannelPreference preference : preferences) {
            for (boolean discord : List.of(true, false)) {
                for (boolean email : List.of(true, false)) {
                    parties.add(ArbitrationParty.of(party(preference, discord, email), ArbitrationPartyRole.WITNESS));
                }
            }
        }
        when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.of(Arbitration.builder().id(ARBITRATION)
                .name("Syn arbitration").subject(ArbitrationSubject.judge(ARBITRATION)).parties(parties).build()));

        listener.onCreated(new ArbitrationCreated(ARBITRATION));

        assertThat(parties).hasSize(12);
        assertThat(sent).as("one notification for each of the nine parties with an address").hasSize(9)
                .allSatisfy(request -> {
                    assertThat(request.templateId()).isEqualTo(ArbitrationTemplates.CREATED);
                    assertThat(request.recipient().policy()).isEqualTo(DeliveryPolicy.IN_ORDER);
                });
        Map<String, Integer> firstByAddress = new HashMap<>();
        for (NotificationRequest request : sent) {
            List<Destination> destinations = request.recipient().destinations();
            String first = destinations.getFirst().getClass().getSimpleName();
            UUID owner = owners.get(destinations.getFirst());
            assertThat(destinations).allSatisfy(destination -> assertThat(owners.get(destination)).isEqualTo(owner));
            assertThat(first).as("first channel of %s", owner).isEqualTo(expectedFirst.get(owner));
            firstByAddress.merge(owner.toString(), 1, Integer::sum);
        }
        assertThat(firstByAddress).as("exactly one notification per party").hasSize(9).allSatisfy((owner, count) ->
                assertThat(count).isEqualTo(1));
        assertThat(logs.list).extracting(ILoggingEvent::getFormattedMessage)
                .filteredOn(message -> message.contains("without a usable address")).hasSize(3)
                .allSatisfy(message -> assertThat(message).doesNotContain("@example.org")
                        .doesNotContain(String.valueOf(DISCORD_BASE).substring(0, 12)).contains("arbitration:" + ARBITRATION));
    }
}
