/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.out.CatalogAccessObserver;
import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.access.EntryAccess;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.DetailAccessOutcome;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Spell;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.spell;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Editorial paging bounds and chief access, cosm telemetry and records without a usable slug.
 */
class RestrictedCatalogQueryServiceCoverageTest {

    private final Spell aysle = spell("Aysle Spell", Set.of("sourcebook-aysle"), null);
    private final Spell core = spell("Core Spell", Set.of(OwnedProducts.FREE_TIER), null);
    private final Spell unnamed = spell("???", Set.of(OwnedProducts.FREE_TIER), null);

    @SuppressWarnings("unchecked")
    private final CatalogPersistencePort<Spell> persistence = mock(CatalogPersistencePort.class);
    private final CatalogUsageObserver usage = mock(CatalogUsageObserver.class);
    private final CatalogAccessObserver observer = mock(CatalogAccessObserver.class);

    private RestrictedCatalogQueryService<Spell> service(final EditorialScope.Grants grants) {
        return new RestrictedCatalogQueryService<>(EntityType.SPELL, persistence, OwnedProducts::anonymous, observer,
                new CatalogAccessPolicy(), usage, () -> grants);
    }

    @Test
    void editorialPagesOutsideTheAllowedRangeAreRejected() {
        var chief = service(new EditorialScope.Grants(true, Set.of()));

        assertThatThrownBy(() -> chief.editorialSearch("", -1, 10)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> chief.editorialSearch("", 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> chief.editorialSearch("", 0, 101)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aChiefSearchesAndReadsEveryRecordWithoutAQuery() {
        when(persistence.findAll()).thenReturn(List.of(core, aysle));
        when(persistence.findById(aysle.id())).thenReturn(Optional.of(aysle));
        var chief = service(new EditorialScope.Grants(true, Set.of()));
        var scoped = service(new EditorialScope.Grants(false, Set.of("sourcebook-other")));

        assertThat(chief.editorialSearch(null, 0, 10).items()).extracting("name")
                .containsExactly("Aysle Spell", "Core Spell");
        assertThat(chief.editorialDetail(aysle.id())).map(detail -> detail.source()).contains(aysle);
        assertThat(scoped.editorialSearch(null, 0, 10).items()).isEmpty();
        assertThat(scoped.editorialDetail(aysle.id())).isEmpty();
    }

    @Test
    void cosmVisitsAreRecordedOnlyForANamedCosmWithCandidates() {
        when(persistence.findByCosm("")).thenReturn(List.of(core));
        when(persistence.findByCosm("aysle")).thenReturn(List.of());
        var reader = service(EditorialScope.Grants.NONE);

        assertThat(reader.findByCosm("")).containsExactly(core);
        assertThat(reader.findByCosm("aysle")).isEmpty();
        verify(usage, never()).cosmAccessed(any());
    }

    @Test
    void anIdentifierWithoutSlugCharactersIsAbsentAndReported() {
        assertThat(service(EditorialScope.Grants.NONE).findByIdentifier("!!!")).isInstanceOf(EntryAccess.Absent.class);

        verify(usage).detailNotFound(CatalogArea.SPELL);
        verify(persistence, never()).findAll();
    }

    @Test
    void recordsWithoutSlugAreReportedByTheirId() {
        when(persistence.findById(unnamed.id())).thenReturn(Optional.of(unnamed));
        assertThat(service(EditorialScope.Grants.NONE).findById(unnamed.id())).isInstanceOf(EntryAccess.Granted.class);
        verify(usage).detailAccessed(CatalogArea.SPELL, unnamed.id().toString(), DetailAccessOutcome.DRM_GRANTED);

        Cosm slugless = new Cosm(id("cosm"), null, "Slugless", null, Set.of(OwnedProducts.FREE_TIER), null, null, null);
        @SuppressWarnings("unchecked")
        CatalogPersistencePort<Cosm> cosms = mock(CatalogPersistencePort.class);
        when(cosms.findById(slugless.id())).thenReturn(Optional.of(slugless));
        var cosmService = new RestrictedCatalogQueryService<>(EntityType.COSM, cosms, OwnedProducts::anonymous,
                observer, new CatalogAccessPolicy(), usage);

        assertThat(cosmService.findById(slugless.id())).isInstanceOf(EntryAccess.Granted.class);
        verify(usage).detailAccessed(CatalogArea.COSM, slugless.id().toString(), DetailAccessOutcome.DRM_GRANTED);
        verify(usage).cosmAccessed(slugless.id().toString());
    }
}
