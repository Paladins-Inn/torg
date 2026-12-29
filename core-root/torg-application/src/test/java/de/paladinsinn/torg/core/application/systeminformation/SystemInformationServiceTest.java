/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.systeminformation;

import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationPolicy;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationStatus;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationViolation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SystemInformationServiceTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-24T12:00:00Z");
    private static final SystemInformationCaller ADMIN = new SystemInformationCaller("admin", true);
    private static final SystemInformationCaller PLAYER = new SystemInformationCaller("player", false);

    private final InMemoryPersistence persistence = new InMemoryPersistence();
    private final AtomicInteger changes = new AtomicInteger();
    private final AtomicInteger nextId = new AtomicInteger();
    private SystemInformationService service;

    @BeforeEach
    void setUp() {
        service = new SystemInformationService(persistence,
                new SystemInformationPolicy(List.of("en", "de"), "en", 100), changes::incrementAndGet,
                Clock.fixed(Instant.from(NOW), ZoneOffset.UTC),
                () -> new UUID(0, nextId.incrementAndGet()));
    }

    private static SystemInformationDraft draft(final String text, final OffsetDateTime start,
                                                final OffsetDateTime end) {
        var texts = new LinkedHashMap<String, String>();
        texts.put("en", text);
        texts.put("de", "  ");
        return new SystemInformationDraft(texts, start, end);
    }

    @Test
    void publishCreatesTheCurrentMessageAndArchivesTheFormerOne() {
        var first = service.publish(draft("First", null, null), ADMIN);
        var second = service.publish(draft("Second", NOW.plusDays(1), NOW.plusDays(2)), ADMIN);

        assertThat(second.getId()).isEqualTo(new UUID(0, 2));
        assertThat(second.getTexts()).containsExactly(Map.entry("en", "Second"));
        assertThat(second.getStatus()).isEqualTo(SystemInformationStatus.CURRENT);
        assertThat(second.getCreated()).isEqualTo(NOW);
        assertThat(second.getModified()).isEqualTo(NOW);
        assertThat(service.findCurrent()).contains(second);
        var archived = persistence.findById(first.getId()).orElseThrow();
        assertThat(archived.getStatus()).isEqualTo(SystemInformationStatus.ARCHIVED);
        assertThat(archived.getArchived()).isEqualTo(NOW);
        assertThat(changes).hasValue(2);
    }

    @Test
    void publishRejectsAnInvalidDraftWithoutChange() {
        service.publish(draft("First", null, null), ADMIN);

        assertThatThrownBy(() -> service.publish(draft(" ", NOW, NOW), ADMIN))
                .isInstanceOfSatisfying(InvalidSystemInformationException.class, exception -> assertThat(
                        exception.violations()).extracting(SystemInformationViolation::code)
                        .containsExactly(SystemInformationViolation.REQUIRED, SystemInformationViolation.PERIOD));
        assertThat(service.findCurrent()).map(message -> message.getTexts().get("en")).contains("First");
        assertThat(changes).hasValue(1);
    }

    @Test
    void findShownRespectsTheTimeWindow() {
        assertThat(service.findShown()).isEmpty();
        service.publish(draft("Later", NOW.plusSeconds(1), null), ADMIN);
        assertThat(service.findShown()).isEmpty();
        assertThat(service.findCurrent()).isPresent();

        service.publish(draft("Now", NOW, NOW.plusDays(1)), ADMIN);
        assertThat(service.findShown()).map(message -> message.getTexts().get("en")).contains("Now");
    }

    @Test
    void editChangesTheCurrentMessageInPlace() {
        var current = service.publish(draft("Typo", null, null), ADMIN);

        var edited = service.edit(current.getId(), current.getVersion(), draft("Fixed", NOW, null), ADMIN);

        assertThat(edited.getId()).isEqualTo(current.getId());
        assertThat(edited.getTexts()).containsEntry("en", "Fixed");
        assertThat(edited.getStart()).isEqualTo(NOW);
        assertThat(edited.isCurrent()).isTrue();
        assertThat(edited.getVersion()).isEqualTo(current.getVersion() + 1);
        assertThat(changes).hasValue(2);
    }

    @Test
    void editOfAnOldMessageWithTheSameWindowKeepsItOld() {
        var old = service.publish(draft("Old", NOW.minusDays(2), NOW.minusDays(1)), ADMIN);
        var current = service.publish(draft("Current", null, null), ADMIN);
        var archived = persistence.findById(old.getId()).orElseThrow();

        var edited = service.edit(old.getId(), archived.getVersion(),
                draft("Old, corrected", NOW.minusDays(2), NOW.minusDays(1)), ADMIN);

        assertThat(edited.isCurrent()).isFalse();
        assertThat(edited.getArchived()).isEqualTo(NOW);
        assertThat(edited.getTexts()).containsEntry("en", "Old, corrected");
        assertThat(service.findCurrent()).contains(current);
    }

    @Test
    void editOfAnOldMessageWithANewOpenWindowMakesItCurrentAgain() {
        var old = service.publish(draft("Old", null, NOW.minusDays(1)), ADMIN);
        var current = service.publish(draft("Current", null, null), ADMIN);
        var archived = persistence.findById(old.getId()).orElseThrow();

        var edited = service.edit(old.getId(), archived.getVersion(), draft("Old again", null, NOW.plusDays(1)), ADMIN);

        assertThat(edited.isCurrent()).isTrue();
        assertThat(edited.getArchived()).isNull();
        assertThat(service.findCurrent()).contains(edited);
        assertThat(persistence.findById(current.getId()).orElseThrow().isCurrent()).isFalse();
    }

    @Test
    void editOfAnOldMessageWithoutEndMakesItCurrentAgain() {
        var old = service.publish(draft("Old", null, NOW.minusDays(1)), ADMIN);
        service.withdraw(ADMIN);
        var archived = persistence.findById(old.getId()).orElseThrow();

        var edited = service.edit(old.getId(), archived.getVersion(), draft("Old again", null, null), ADMIN);

        assertThat(edited.isCurrent()).isTrue();
    }

    @Test
    void editOfAnOldMessageWithAMovedWindowThatHasEndedKeepsItOld() {
        var old = service.publish(draft("Old", null, NOW.minusDays(2)), ADMIN);
        service.withdraw(ADMIN);
        var archived = persistence.findById(old.getId()).orElseThrow();

        var edited = service.edit(old.getId(), archived.getVersion(), draft("Old", null, NOW.minusSeconds(1)), ADMIN);

        assertThat(edited.isCurrent()).isFalse();
        assertThat(service.findCurrent()).isEmpty();
    }

    @Test
    void editChecksIdVersionAndDraft() {
        var current = service.publish(draft("Current", null, null), ADMIN);
        var unknown = UUID.randomUUID();

        assertThatThrownBy(() -> service.edit(unknown, 0L, draft("x", null, null), ADMIN))
                .isInstanceOf(SystemInformationNotFoundException.class).hasMessageContaining(unknown.toString());
        assertThatThrownBy(() -> service.edit(current.getId(), current.getVersion() + 1, draft("x", null, null), ADMIN))
                .isInstanceOf(SystemInformationConflictException.class);
        assertThatThrownBy(() -> service.edit(current.getId(), null, draft("x", null, null), ADMIN))
                .isInstanceOfSatisfying(InvalidSystemInformationException.class, exception -> assertThat(
                        exception.violations()).extracting(SystemInformationViolation::field).containsExactly("version"));
        assertThatThrownBy(() -> service.edit(current.getId(), current.getVersion(), draft("", null, null), ADMIN))
                .isInstanceOf(InvalidSystemInformationException.class)
                .hasMessageContaining("The text in the default language is required.");
    }

    @Test
    void withdrawArchivesTheCurrentMessage() {
        var current = service.publish(draft("Current", null, null), ADMIN);

        assertThat(service.withdraw(ADMIN)).map(SystemInformation::getId).contains(current.getId());
        assertThat(service.findCurrent()).isEmpty();
        assertThat(persistence.findById(current.getId())).isPresent();
        assertThat(changes).hasValue(2);

        assertThat(service.withdraw(ADMIN)).isEmpty();
        assertThat(changes).hasValue(2);
    }

    @Test
    void findByIdAndHistoryAreForAdmins() {
        var first = service.publish(draft("First", null, null), ADMIN);
        service.publish(draft("Second", null, null), ADMIN);

        assertThat(service.findById(first.getId(), ADMIN)).isPresent();
        var history = service.findHistory(-1, 500, ADMIN);
        assertThat(history.content()).extracting(SystemInformation::getId).containsExactly(first.getId());
        assertThat(history.page()).isZero();
        assertThat(history.size()).isEqualTo(SystemInformationService.MAX_PAGE_SIZE);
        assertThat(service.findHistory(0, 501, ADMIN).size()).isEqualTo(500);
        assertThat(service.findHistory(0, 0, ADMIN).size()).isEqualTo(1);
    }

    @Test
    void everyAdminUseCaseRejectsOtherCallers() {
        var id = UUID.randomUUID();
        var draft = draft("x", null, null);
        for (SystemInformationCaller caller : new SystemInformationCaller[] {PLAYER, null}) {
            assertThatThrownBy(() -> service.publish(draft, caller))
                    .isInstanceOf(SystemInformationAccessDeniedException.class);
            assertThatThrownBy(() -> service.edit(id, 0L, draft, caller))
                    .isInstanceOf(SystemInformationAccessDeniedException.class);
            assertThatThrownBy(() -> service.withdraw(caller))
                    .isInstanceOf(SystemInformationAccessDeniedException.class);
            assertThatThrownBy(() -> service.findById(id, caller))
                    .isInstanceOf(SystemInformationAccessDeniedException.class);
            assertThatThrownBy(() -> service.findHistory(0, 10, caller))
                    .isInstanceOf(SystemInformationAccessDeniedException.class);
        }
        assertThat(changes).hasValue(0);
    }

    @Test
    void thePageCountsItsPages() {
        assertThat(new SystemInformationPage(List.of(), 0, 10, 0).totalPages()).isEqualTo(1);
        assertThat(new SystemInformationPage(List.of(), 0, 10, 10).totalPages()).isEqualTo(1);
        assertThat(new SystemInformationPage(List.of(), 0, 10, 11).totalPages()).isEqualTo(2);
    }

    @Test
    void theNoOpListenerAndTheExceptionsCarryTheirData() {
        SystemInformationChangeListener.NO_OP.changed();
        var cause = new IllegalStateException("cause");

        assertThat(new SystemInformationConflictException("conflict", cause)).hasCause(cause).hasMessage("conflict");
        assertThat(new SystemInformationAccessDeniedException("denied")).hasMessage("denied");
    }

    /** A persistence fake with versions, like the JPA adapter. */
    private static final class InMemoryPersistence implements SystemInformationPersistencePort {
        private final Map<UUID, SystemInformation> stored = new LinkedHashMap<>();

        @Override
        public SystemInformation save(final SystemInformation message) {
            var known = stored.get(message.getId());
            if (known != null && !known.getVersion().equals(message.getVersion())) {
                throw new SystemInformationConflictException("stale");
            }
            if (message.isCurrent() && stored.values().stream()
                    .anyMatch(other -> other.isCurrent() && !other.getId().equals(message.getId()))) {
                throw new SystemInformationConflictException("two current messages");
            }
            var saved = message.toBuilder().version(known == null ? 0L : known.getVersion() + 1).build();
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
            List<SystemInformation> archived = new ArrayList<>(stored.values().stream()
                    .filter(message -> !message.isCurrent())
                    .sorted(Comparator.comparing(SystemInformation::getArchived).reversed()).toList());
            var content = archived.stream().skip((long) page * size).limit(size).toList();
            return new SystemInformationPage(content, page, size, archived.size());
        }
    }
}
