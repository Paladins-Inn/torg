/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentChange;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentHoldChanged;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentRepetitionPlanned;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The consent to the naming of an operative in Core Earth News in the domain model (ADR-041). All data is synthetic. */
class NewsConsentModelTest {
    private static final Clock CREATED = Clock.fixed(Instant.parse("2026-12-12T10:15:30Z"), ZoneOffset.UTC);
    private static final Clock LATER = Clock.fixed(Instant.parse("2026-12-28T08:00:00Z"), ZoneOffset.UTC);
    private static final UUID OWNER = UUID.fromString("90000000-0000-4000-8000-000000000001");
    private static final Instant CHANGED = LATER.instant();

    private static Operative consented() {
        return Operative.newFor(OWNER, CREATED).toBuilder().name("Syn Runner").build()
                .grantNewsConsent("2026-12-28", LATER);
    }

    @Test
    void theConsentIsOffByDefaultAndGrantedWithTheTimeAndTheDeclaration() {
        assertThat(Operative.newFor(OWNER, CREATED).hasNewsConsent()).isFalse();
        Operative granted = consented();
        assertThat(granted.hasNewsConsent()).isTrue();
        assertThat(granted.getNewsConsent()).isEqualTo(new NewsConsent(OffsetDateTime.now(LATER), "2026-12-28"));
        assertThat(granted.getModified()).isEqualTo(OffsetDateTime.now(LATER));
    }

    @Test
    void anotherOwnerTheDeletionAndTheWithdrawalEndIt() {
        assertThat(consented().endNewsConsent(LATER).hasNewsConsent()).isFalse();
        assertThat(consented().assignOwner(UUID.randomUUID(), LATER).hasNewsConsent()).isFalse();
        assertThat(consented().pseudonymize(LATER).hasNewsConsent()).isFalse();
        assertThat(consented().pseudonymize(LATER).reactivate(LATER).hasNewsConsent()).isFalse();
        assertThat(consented().releaseToOrganisation(LATER).hasNewsConsent()).isFalse();
    }

    @Test
    void retiringAndReactivatingKeepIt() {
        assertThat(consented().retire(LATER).hasNewsConsent()).isTrue();
        assertThat(consented().retire(LATER).reactivate(LATER).hasNewsConsent()).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"2030-03-15T10:00:00Z, 2034-01-01T00:00:00Z", "2030-12-31T23:59:59Z, 2034-01-01T00:00:00Z",
            "2031-01-01T00:00:00Z, 2035-01-01T00:00:00Z", "2028-02-29T12:00:00Z, 2032-01-01T00:00:00Z"})
    void theEvidenceStaysThreeYearsToTheEndOfTheYear(final Instant deleted, final OffsetDateTime end) {
        assertThat(NewsConsentEvidence.endOfRetention(deleted)).isEqualTo(end);
    }

    @Test
    void anEvidenceNeverShowsPersonalDataAsText() {
        NewsConsentEvidence evidence = NewsConsentEvidence.builder().operative(OWNER).declaration("2026-12-28")
                .handlerName("SYN Handler").handlerEmail("syn@example.invalid").build();
        assertThat(evidence.toString()).doesNotContain("SYN Handler").doesNotContain("example.invalid");
        assertThat(evidence.isHeld()).isFalse();
        assertThat(evidence.toBuilder().heldSince(OffsetDateTime.now(LATER)).build().isHeld()).isTrue();
        assertThat(evidence.toBuilder().handlerName("other").build()).isEqualTo(evidence);
    }

    @Test
    void theRepetitionsKeepTheirTimesFromTheChange() {
        NewsConsentRepetition repetition = new NewsConsentRepetition(Duration.ofHours(2), Duration.ofHours(24));
        assertThat(repetition.first(CHANGED)).isEqualTo(CHANGED.plus(Duration.ofHours(2)));
        int count = 1;
        Instant next = repetition.first(CHANGED);
        while (repetition.next(CHANGED, next).isPresent()) {
            next = repetition.next(CHANGED, next).orElseThrow();
            count++;
        }
        assertThat(count).as("every 2 h for 24 h").isEqualTo(12);
        assertThat(next).isEqualTo(CHANGED.plus(Duration.ofHours(24)));
        assertThat(repetition.next(CHANGED, CHANGED.plus(Duration.ofMinutes(301))))
                .as("missed ones are not made up for").contains(CHANGED.plus(Duration.ofHours(6)));
        assertThat(repetition.next(CHANGED, CHANGED.plus(Duration.ofDays(9)))).isEmpty();
    }

    @Test
    void impossibleRepetitionsAreRefused() {
        assertThatThrownBy(() -> new NewsConsentRepetition(Duration.ZERO, Duration.ofHours(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NewsConsentRepetition(Duration.ofHours(2), Duration.ofHours(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aDeclarationHasAText() {
        assertThat(new NewsConsentDeclaration("2026-12-28", "en", List.of("One", "Two")).text())
                .isEqualTo("One\n\nTwo");
        assertThatThrownBy(() -> new NewsConsentDeclaration("2026-12-28", "en", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aChangeOfTheConsentNeedsItsLegalEntry() {
        EventHistoryEntry entry = EventHistoryEntry.of(HistoryOwnerType.OPERATIVE, OWNER, HistoryType.PRIVATE, "key",
                false);
        Operative operative = consented();
        assertThatThrownBy(() -> new OperativeEvent(DcisChange.UPDATED, operative, EventHistory.of(OWNER, null, entry),
                null, NewsConsentChange.GRANTED)).isInstanceOf(IllegalArgumentException.class);
        assertThat(new OperativeEvent(DcisChange.UPDATED, operative,
                EventHistory.of(OWNER, null, entry.asLegal()), null, NewsConsentChange.GRANTED).newsConsent())
                .isEqualTo(NewsConsentChange.GRANTED);
        assertThat(Arrays.stream(NewsConsentChange.values()).filter(change -> !change.isEnd()))
                .containsExactly(NewsConsentChange.GRANTED, NewsConsentChange.RENEWED);
        assertThat(new NewsConsentHoldChanged(OWNER, true, null).held()).isTrue();
        assertThatThrownBy(() -> new NewsConsentHoldChanged(null, true, OWNER))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void aPlannedRepetitionNamesTheNumberOfOperatives() {
        NewsConsentRepetitionPlanned event = new NewsConsentRepetitionPlanned(3, OWNER);
        assertThat(event.operatives()).isEqualTo(3);
        assertThat(event.actor()).isEqualTo(OWNER);
    }

    @Test
    void theViolationsHaveAMessage() {
        assertThat(Violation.of("f", Violation.UNCONFIRMED).message()).isEqualTo("f: The statement must be confirmed.");
        assertThat(Violation.of("f", Violation.LANGUAGE).message()).contains("language of the DCIS");
    }
}
