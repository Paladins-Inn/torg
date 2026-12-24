/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.systeminformation;

import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** The author of a system information (ADR-059): the creator, after a change the last editor. */
class SystemInformationAuthorTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-24T12:00:00Z");
    private static final SystemInformationCaller ANNA = new SystemInformationCaller("Anna Admin", true);
    private static final SystemInformationCaller BERT = new SystemInformationCaller("Bert Boss", true);

    private final Map<UUID, SystemInformation> stored = new LinkedHashMap<>();
    private final AtomicInteger ids = new AtomicInteger();
    private SystemInformationService service;

    @BeforeEach
    void setUp() {
        var persistence = new SystemInformationPersistencePort() {
            @Override
            public SystemInformation save(final SystemInformation message) {
                var saved = message.toBuilder().version(message.getVersion() == null ? 0L : message.getVersion() + 1)
                        .build();
                stored.put(saved.getId(), saved);
                return saved;
            }

            @Override
            public Optional<SystemInformation> findById(final UUID id) {
                return Optional.ofNullable(stored.get(id));
            }

            @Override
            public Optional<SystemInformation> findCurrent() {
                return stored.values().stream().filter(SystemInformation::isCurrent).findFirst();
            }

            @Override
            public SystemInformationPage findArchived(final int page, final int size) {
                throw new UnsupportedOperationException();
            }
        };
        service = new SystemInformationService(persistence,
                new SystemInformationPolicy(List.of("en"), "en", 100), () -> { },
                Clock.fixed(Instant.from(NOW), ZoneOffset.UTC), () -> new UUID(0, ids.incrementAndGet()));
    }

    private static SystemInformationDraft draft(final String text) {
        return new SystemInformationDraft(Map.of("en", text), null, null);
    }

    @Test
    void theCreatorIsTheAuthor() {
        assertThat(service.publish(draft("First"), ANNA).getAuthor()).isEqualTo("Anna Admin");
    }

    @Test
    void theLastEditorBecomesTheAuthorOfAChangedMessage() {
        var created = service.publish(draft("First"), ANNA);

        var changed = service.edit(created.getId(), created.getVersion(), draft("Second"), BERT);

        assertThat(changed.getAuthor()).isEqualTo("Bert Boss");
    }

    @Test
    void theDeletingAdminBecomesTheAuthorOfTheArchivedMessage() {
        service.publish(draft("First"), ANNA);

        var archived = service.withdraw(BERT).orElseThrow();

        assertThat(archived.getAuthor()).isEqualTo("Bert Boss");
    }

    @Test
    void aReplacementKeepsTheAuthorOfTheReplacedMessage() {
        var first = service.publish(draft("First"), ANNA);

        service.publish(draft("Second"), BERT);

        assertThat(stored.get(first.getId()).getAuthor()).isEqualTo("Anna Admin");
    }

    @Test
    void aBlankNameStoresNoAuthor() {
        assertThat(service.publish(draft("First"), new SystemInformationCaller(" ", true)).getAuthor()).isNull();
    }
}
