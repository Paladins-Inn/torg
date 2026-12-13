/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.DetailAccessOutcome;
import de.paladinsinn.torg.codex.domain.model.Article;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Usage telemetry of the public reference queries for missing, unnamed and non-catalog records.
 */
class CatalogQueryServiceCoverageTest {

    private final Article rules = new Article(id("rules"), "Rules", null, "text", null);
    private final Article unnamed = new Article(id("unnamed"), "!!!", null, "text", null);

    @SuppressWarnings("unchecked")
    private final CatalogPersistencePort<Article> persistence = mock(CatalogPersistencePort.class);
    private final CatalogUsageObserver usage = mock(CatalogUsageObserver.class);
    private final CatalogQueryService<Article> tracked =
            new CatalogQueryService<>(CatalogArea.ARTICLE, persistence, usage);
    private final CatalogQueryService<Article> untracked = new CatalogQueryService<>(persistence);

    @Test
    void listingAnAreaRecordsOneCategoryVisit() {
        when(persistence.findAll()).thenReturn(List.of(rules));

        assertThat(tracked.findAll()).containsExactly(rules);
        verify(usage).categoryAccessed(CatalogArea.ARTICLE);
    }

    @Test
    void aMissingIdIsReportedOnlyWhenTheAreaIsKnown() {
        UUID missing = id("missing");
        when(persistence.findById(missing)).thenReturn(Optional.empty());

        assertThat(tracked.findById(missing)).isEmpty();
        assertThat(untracked.findById(missing)).isEmpty();
        verify(usage).detailNotFound(CatalogArea.ARTICLE);
    }

    @Test
    void aRecordWhoseNameYieldsNoSlugIsReportedByItsId() {
        when(persistence.findById(unnamed.id())).thenReturn(Optional.of(unnamed));

        assertThat(tracked.findById(unnamed.id())).contains(unnamed);
        verify(usage).detailAccessed(CatalogArea.ARTICLE, unnamed.id().toString(), DetailAccessOutcome.PUBLIC_REFERENCE);
    }

    @Test
    void anIdentifierWithoutSlugCharactersIsNotFoundWithoutReadingTheArea() {
        assertThat(tracked.findByIdentifier("!!!")).isEmpty();
        assertThat(untracked.findByIdentifier("  ")).isEmpty();

        verify(usage).detailNotFound(CatalogArea.ARTICLE);
        verify(persistence, never()).findAll();
    }

    @Test
    void anUnknownSlugIsReportedOnlyWhenTheAreaIsKnown() {
        when(persistence.findAll()).thenReturn(List.of(rules));

        assertThat(untracked.findByIdentifier("other")).isEmpty();
        verifyNoInteractions(usage);
        assertThat(tracked.findByIdentifier("other")).isEmpty();
        verify(usage).detailNotFound(CatalogArea.ARTICLE);
    }

    @Test
    @SuppressWarnings("unchecked")
    void slugLookupsNeedCatalogEntriesAndFindNothingInOtherRecords() {
        CatalogPersistencePort<String> plain = mock(CatalogPersistencePort.class);
        when(plain.findAll()).thenReturn(List.of("rules"));
        CatalogQueryService<String> service = new CatalogQueryService<>(CatalogArea.ARTICLE, plain, usage);

        assertThat(service.findByIdentifier("rules")).isEmpty();
        verify(usage).detailNotFound(CatalogArea.ARTICLE);
    }

    @Test
    void aNonCatalogRecordIsReportedUnderAGenericSlug() {
        @SuppressWarnings("unchecked")
        CatalogPersistencePort<String> plain = mock(CatalogPersistencePort.class);
        UUID key = id("plain");
        when(plain.findById(key)).thenReturn(Optional.of("value"));
        CatalogQueryService<String> service = new CatalogQueryService<>(CatalogArea.TAG, plain, usage);

        assertThat(service.findById(key)).contains("value");
        verify(usage).detailAccessed(CatalogArea.TAG, "entry", DetailAccessOutcome.PUBLIC_REFERENCE);
    }

    @Test
    void cosmVisitsAreRecordedOnlyForANamedCosmWithMatches() {
        when(persistence.findByCosm("aysle")).thenReturn(List.of());
        when(persistence.findByCosm("")).thenReturn(List.of(rules));

        assertThat(tracked.findByCosm("aysle")).isEmpty();
        assertThat(tracked.findByCosm("")).containsExactly(rules);

        verify(usage, org.mockito.Mockito.times(2)).categoryAccessed(CatalogArea.ARTICLE);
        verify(usage, never()).cosmAccessed(any());
    }
}
