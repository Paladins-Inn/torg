/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.core.notifications.api.UserNotificationRequested;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeAssigned;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * The link of an arbitration notification is built from the configured base URL, which may end in any number of
 * slashes; stripping them MUST NOT take time that grows with their number.
 */
class ArbitrationNotificationLinkTest {
    private static final UUID ARBITRATION = UUID.randomUUID();

    private final List<Object> events = new ArrayList<>();
    private final DcisNotificationProperties properties = new DcisNotificationProperties();

    private String linkFor(final String baseUrl) {
        ArbitrationPersistencePort arbitrations = Mockito.mock(ArbitrationPersistencePort.class);
        Mockito.when(arbitrations.findById(ARBITRATION)).thenReturn(Optional.of(Arbitration.builder()
                .id(ARBITRATION).name("Syn arbitration").subject(ArbitrationSubject.judge(ARBITRATION))
                .parties(List.of()).build()));
        properties.setBaseUrl(baseUrl);
        events.clear();
        new ArbitrationNotificationListener(arbitrations, Mockito.mock(UserProfilePersistencePort.class),
                events::add, properties)
                .onJudgeAssigned(new ArbitrationJudgeAssigned(ARBITRATION, UUID.randomUUID(), true));
        assertThat(events).singleElement().isInstanceOf(UserNotificationRequested.class);
        return ((ArbitrationTemplates.JudgeAssigned) ((UserNotificationRequested) events.getFirst()).model())
                .link().url();
    }

    @Test
    void everyTrailingSlashOfTheBaseUrlIsRemoved() {
        assertThat(linkFor("https://dcis.example.org///")).isEqualTo("https://dcis.example.org/arbitrations/" + ARBITRATION);
        assertThat(linkFor(" https://dcis.example.org/ ")).isEqualTo("https://dcis.example.org/arbitrations/" + ARBITRATION);
        assertThat(linkFor("https://dcis.example.org/app")).isEqualTo("https://dcis.example.org/app/arbitrations/" + ARBITRATION);
    }

    @Test
    void aBaseUrlWithManyTrailingSlashesIsStrippedInLinearTime() {
        // Many slashes that no end of the text follows: the worst case of the former pattern "/+$".
        String base = "https://dcis.example.org" + "/".repeat(100_000) + "x";

        assertTimeoutPreemptively(Duration.ofSeconds(5), () ->
                assertThat(linkFor(base)).isEqualTo(base + "/arbitrations/" + ARBITRATION));
    }
}
