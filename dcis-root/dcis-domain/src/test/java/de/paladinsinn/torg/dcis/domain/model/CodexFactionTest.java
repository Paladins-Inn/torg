/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The state of the Torg Codex in the factions and cosms of the DCIS (ADR-043), and its markup as plain text. */
class CodexFactionTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-29T10:00:00Z"), ZoneOffset.UTC);
    private static final UUID ID = new UUID(1, 1);
    private static final Faction STORED = Faction.newFor("syn", "SYN", "Stored text", "aysle", ID, "Stored system", CLOCK);

    private static final Cosm UNKNOWN = new Cosm(new UUID(2, 1), "unknown", "Unknown", null, null);

    private static CodexFaction event(final boolean restricted, final String system, final String text) {
        return new CodexFaction(ID, 7, false, restricted, "syn", "SYN new", null, system, text);
    }

    @Test
    void aFreeFactionTakesTheValuesOver() {
        Faction changed = STORED.withCodexState(event(false, "New system", "New text"),
                new Cosm(new UUID(1, 2), "tharkold", "Tharkold", null, null), UNKNOWN);

        assertThat(changed.getName()).isEqualTo("SYN new");
        assertThat(changed.getDescription()).isEqualTo("New text");
        assertThat(changed.getSystemName()).isEqualTo("New system");
        assertThat(changed.getCosm()).isEqualTo("tharkold");
        assertThat(changed.getCosmId()).isEqualTo(new UUID(1, 2));
        assertThat(changed.getCodexRevision()).isEqualTo(7);
        assertThat(STORED.withCodexState(event(false, " ", null), null, UNKNOWN)).satisfies(cleared -> {
            assertThat(cleared.getSystemName()).isNull();
            assertThat(cleared.getDescription()).as("a text of the DCIS stays").isEqualTo("Stored text");
            assertThat(cleared.getCosm()).isEqualTo("aysle");
        });
    }

    @Test
    void aRestrictedFactionKeepsWhatTheTorgCodexHides() {
        Faction changed = STORED.withCodexState(event(true, null, null), null, UNKNOWN);

        assertThat(changed.getName()).isEqualTo("SYN new");
        assertThat(changed.getDescription()).isEqualTo("Stored text");
        assertThat(changed.getSystemName()).isEqualTo("Stored system");
        assertThat(changed.getCosm()).isEqualTo("aysle");
        assertThat(changed.withheldFields()).isEmpty();
    }

    /** What the Torg Codex sent while the faction was free disappears with it; what the DCIS had itself stays. */
    @Test
    void aBoundFactionLosesWhatTheTorgCodexSentWhileItWasFree() {
        Faction hidden = Faction.newFor("syn", "SYN", null, "unknown", UNKNOWN.id(), null, CLOCK);
        Cosm cosm = new Cosm(new UUID(1, 2), "tharkold", "Tharkold", null, null);
        Faction free = hidden.withCodexState(event(false, "System", "Text"), cosm, UNKNOWN);

        Faction bound = free.withCodexState(event(true, null, null), null, UNKNOWN);

        assertThat(free.withheldFields()).isEmpty();
        assertThat(bound.getDescription()).isNull();
        assertThat(bound.getSystemName()).isNull();
        assertThat(bound.getCosm()).isEqualTo("unknown");
        assertThat(bound.getCosmId()).isEqualTo(UNKNOWN.id());
        assertThat(bound.withheldFields()).containsExactlyInAnyOrder("cosm", "systemName", "description");
        assertThat(bound.withCodexState(event(true, null, null), null, UNKNOWN).withheldFields()).hasSize(3);

        Faction again = bound.withCodexState(event(false, "System 2", "Text 2"), cosm, UNKNOWN);

        assertThat(again.getDescription()).isEqualTo("Text 2");
        assertThat(again.getSystemName()).isEqualTo("System 2");
        assertThat(again.getCosm()).isEqualTo("tharkold");
        assertThat(again.withheldFields()).isEmpty();
    }

    @Test
    void aCensoredDescriptionReplacesTheOneThatWasFree() {
        Faction free = STORED.withCodexState(event(false, "System", "Text"), null, UNKNOWN);

        Faction censored = free.withCodexState(event(false, "System", null), null, UNKNOWN);

        assertThat(censored.getDescription()).isNull();
        assertThat(censored.getSystemName()).isEqualTo("System");
        assertThat(censored.getCosm()).as("a cosm of the DCIS stays").isEqualTo("aysle");
        assertThat(censored.withheldFields()).containsExactly("description");
    }

    @Test
    void aFactionIsWithdrawnOnceAndCanComeBack() {
        Faction withdrawn = STORED.withdraw(CLOCK);

        assertThat(STORED.isWithdrawn()).isFalse();
        assertThat(withdrawn.isWithdrawn()).isTrue();
        assertThat(withdrawn.getWithdrawn()).isEqualTo(OffsetDateTime.now(CLOCK));
        assertThat(withdrawn.withdraw(Clock.systemUTC())).isSameAs(withdrawn);
        assertThat(withdrawn.delete(CLOCK).reinstate()).satisfies(back -> {
            assertThat(back.isWithdrawn()).isFalse();
            assertThat(back.isDeleted()).isFalse();
        });
    }

    @Test
    void aCosmIsDeletedWithATimeOnly() {
        assertThat(new Cosm(ID, "syn", "SYN", null, null).isDeleted()).isFalse();
        assertThat(new Cosm(ID, "syn", "SYN", OffsetDateTime.now(CLOCK), 1L).isDeleted()).isTrue();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "NONE", value = {
            "Uses <perk:negation> and <spell-list:demon-magic>. | Uses Negation and Demon Magic.",
            "Costs [shock] and [BD] today. | Costs shock and BD today.",
            "See [the page](https://example.org) now. | See [the page](https://example.org) now.",
            "[HTML:<strong>Bold</strong> text<br>] stays. | Bold text stays.",
            "[HTML:<q lang=\"de\">Vor!</q>] and [HTML:costs $5] | Vor! and costs $5",
            "Before. [BLOCK:threat:ape] | Before.",
            "[block:threat:ape] | NONE",
            "**Bold** 1 < 2 | **Bold** 1 < 2",
            "NONE | NONE"
    })
    void noMarkupOfTheTorgCodexReachesTheReader(final String source, final String expected) {
        assertThat(CodexMarkup.readable(source)).isEqualTo(expected);
    }

    @Test
    void aRemovedCardLeavesOneEmptyLine() {
        assertThat(CodexMarkup.readable("First.\n\n[BLOCK:threat:ape]\n\nSecond.")).isEqualTo("First.\n\nSecond.");
    }
}
