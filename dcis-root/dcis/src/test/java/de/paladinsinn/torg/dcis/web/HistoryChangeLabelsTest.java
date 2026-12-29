/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Period;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Every visible field of the DCIS data objects has a label, and the values are readable (ADR-044, ADR-066). */
class HistoryChangeLabelsTest {
    private static final UUID KNOWN = UUID.fromString("00000000-0000-4000-8000-000000000001");

    private final MessageLocalizer t = TestLocalizer.create();
    private final UserTime time = mock(UserTime.class);
    private final HistoryChangeLabels labels = new HistoryChangeLabels(t, time, slug -> "Faction " + slug,
            Map.of(KNOWN, "SYN Agent"));

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @BeforeEach
    void useEnglish() {
        LocaleContextHolder.setLocale(Locale.UK);
    }

    @ParameterizedTest
    @ValueSource(strings = {"name", "faction", "cosm", "occupation", "portraitUrl", "xp", "description", "deleted", "notes",
        "owner", "newsConsentSince", "newsConsentDeclaration", "slug", "systemName", "logo", "favicon", "symbol",
        "logo.imageId", "logo.sourceUrl", "logo.alt", "factions", "start", "period", "published", "driveThruUrl",
        "successCriteria", "goodSuccessCriteria", "outstandingSuccessCriteria", "imageUrl", "mission", "date", "timeZone",
        "location", "maxOperatives", "reservedPlaces", "team", "team.operative", "team.status", "team.ownerConsent",
        "team.commanderConsent", "team.success", "briefing", "success", "note", "publishDate", "internalNote",
        "subjectType", "subjectId", "subjectFirst", "subjectSecond", "claim", "judgment", "judge", "startedBy", "parties",
        "parties.profile", "parties.role", "blocklist", "blocklist.first", "blocklist.second", "blocklist.addedBy",
        "ced", "shortDescription", "factions.side", "withdrawn"})
    void everyFieldHasALabel(final String path) {
        assertThat(labels.field(path)).isNotBlank().doesNotStartWith("field.");
    }

    @Test
    void theValuesAreReadable() {
        when(time.period(Period.ofMonths(3))).thenReturn("3 months");

        assertThat(labels.value("team.operative", KNOWN)).contains("SYN Agent");
        assertThat(labels.value("owner", UUID.randomUUID())).isEmpty();
        assertThat(labels.value("faction", "syn")).contains("Faction syn");
        assertThat(labels.value("factions", "syn")).contains("Faction syn");
        assertThat(labels.value("cosm", "core-earth")).contains("Core Earth");
        assertThat(labels.value("factions.side", "VILLAIN")).contains("Villains");
        assertThat(labels.value("period", "P3M")).contains("3 months");
        assertThat(labels.value("team.success", "GOOD")).contains("Good success");
        assertThat(labels.value("team.status", "CONFIRMED")).contains("Confirmed");
        assertThat(labels.value("parties.role", "WITNESS")).contains("Witness");
        assertThat(labels.value("subjectType", "BLOCKLIST_ENTRY")).contains("Entry of an arbitration-blocklist");
        assertThat(labels.value("name", "SYN")).isEmpty();
        assertThat(labels.value("xp", 5L)).isEmpty();
    }
}
