/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.ReportEntityMapperImpl;
import de.paladinsinn.torg.dcis.data.model.ReportParticipant;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_A;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.entry;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.member;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.report;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class JpaReportPersistenceAdapterTest {
    private static final Pageable LATEST_FIRST = org.springframework.data.domain.PageRequest.of(0, 10,
            Sort.by(Sort.Order.desc("ced").nullsLast(), Sort.Order.desc("date")).and(Sort.by("id")));

    private ReportRepository repository;
    private HistoryPersistencePort history;
    private JpaReportPersistenceAdapter adapter;

    @BeforeEach
    void setUp() {
        repository = mock(ReportRepository.class);
        history = mock(HistoryPersistencePort.class);
        adapter = new JpaReportPersistenceAdapter(repository, new ReportEntityMapperImpl());
    }

    @Test
    void requiresAllCollaborators() {
        ReportEntityMapperImpl mapper = new ReportEntityMapperImpl();

        assertThatNullPointerException().isThrownBy(() -> new JpaReportPersistenceAdapter(null, mapper));
        assertThatNullPointerException().isThrownBy(() -> new JpaReportPersistenceAdapter(repository, null));
    }

    @Test
    void findsReportsWithTheirTeamById() {
        UUID operative = UUID.randomUUID();
        de.paladinsinn.torg.dcis.data.model.Report stored = entity(UUID.randomUUID(), operative);
        when(repository.findById(stored.getId())).thenReturn(Optional.of(stored));

        assertThat(adapter.findById(stored.getId())).hasValueSatisfying(report -> {
            assertThat(report.getName()).isEqualTo("Syn Report");
            assertThat(report.getVersion()).isEqualTo(5);
            assertThat(report.getTeam()).extracting(OperativeReportDebrief::getOperative,
                            OperativeReportDebrief::getStatus, OperativeReportDebrief::getSuccess)
                    .containsExactly(tuple(operative, ParticipationStatus.CONFIRMED, OutcomeLevel.GOOD));
        });
        assertThat(adapter.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchesAndPagesTheLatestDateFirst() {
        when(repository.findAll(any(Specification.class), eq(LATEST_FIRST)))
                .thenReturn(new PageImpl<>(List.of(entity(UUID.randomUUID(), UUID.randomUUID())), LATEST_FIRST, 1));
        PageRequest request = new PageRequest(0, 10);

        Page<Report> search = adapter.search(ALPHA, ReportFilter.all(), null, request);
        Page<Report> ofOperative = adapter.findByParticipant(UUID.randomUUID(), false, PLAYER_A, request);
        Page<Report> ofNote = adapter.findByNote(UUID.randomUUID(), true, null, request);

        assertThat(List.of(search, ofOperative, ofNote)).allSatisfy(page -> {
            assertThat(page.content()).extracting(Report::getName).containsExactly("Syn Report");
            assertThat(page.totalElements()).isEqualTo(1);
        });
    }

    @Test
    void savesANewReportWithoutWritingHistory() {
        UUID operative = UUID.randomUUID();
        Report report = report("Syn Report", ALPHA, COMMANDER, null, BASE,
                member(operative, ParticipationStatus.CONFIRMED).withDebrief("Synthetic text", OutcomeLevel.FAILED));
        when(repository.findById(report.getId())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        HistoryEntry entry = entry(HistoryOwnerType.REPORT, report.getId(), COMMANDER, "Created");

        Report saved = adapter.save(report);

        ArgumentCaptor<de.paladinsinn.torg.dcis.data.model.Report> stored =
                ArgumentCaptor.forClass(de.paladinsinn.torg.dcis.data.model.Report.class);
        verify(repository).saveAndFlush(stored.capture());
        // The history recorder writes the entry from the domain event of the use case (ADR-053).
        verifyNoInteractions(history);
        assertThat(stored.getValue().getTeam()).extracting(ReportParticipant::getOperative,
                        ReportParticipant::getDescription, ReportParticipant::getSuccess)
                .containsExactly(tuple(operative, "Synthetic text", OutcomeLevel.FAILED));
        assertThat(saved.getId()).isEqualTo(report.getId());
    }

    @Test
    void updatesTheStoredReportAndKeepsItsVersionAndCreationTime() {
        UUID id = UUID.randomUUID();
        UUID note = UUID.randomUUID();
        de.paladinsinn.torg.dcis.data.model.Report stored = entity(id, UUID.randomUUID());
        when(repository.findById(id)).thenReturn(Optional.of(stored));
        when(repository.saveAndFlush(stored)).thenReturn(stored);
        Report changed = report("Syn Renamed", ALPHA, COMMANDER, note, BASE.plusDays(1)).toBuilder()
                .id(id).version(0).created(BASE.plusDays(8)).build();

        adapter.save(changed);

        assertThat(stored.getVersion()).isEqualTo(5);
        assertThat(stored.getCreated()).isEqualTo(BASE);
        assertThat(stored.getName()).isEqualTo("Syn Renamed");
        assertThat(stored.getNote()).isEqualTo(note);
        assertThat(stored.getTeam()).isEmpty();
    }

    @Test
    void savesAReportWithoutIdAsNewOne() {
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        adapter.save(report("Syn Report", ALPHA, COMMANDER, null, BASE).toBuilder().id(null).build());

        verify(repository, never()).findById(any());
    }

    private static de.paladinsinn.torg.dcis.data.model.Report entity(final UUID id, final UUID operative) {
        ReportParticipant participant = new ReportParticipant();
        participant.setOperative(operative);
        participant.setStatus(ParticipationStatus.CONFIRMED);
        participant.setDescription("Synthetic text");
        participant.setSuccess(OutcomeLevel.GOOD);
        de.paladinsinn.torg.dcis.data.model.Report entity = new de.paladinsinn.torg.dcis.data.model.Report();
        entity.setId(id);
        entity.setVersion(5);
        entity.setCreated(BASE);
        entity.setName("Syn Report");
        entity.setCommander(COMMANDER);
        entity.setFaction(ALPHA);
        entity.setDate(BASE);
        entity.setSuccess(OutcomeLevel.SUCCESS);
        entity.setTeam(new LinkedHashSet<>(List.of(participant)));
        return entity;
    }
    @Test
    void findsEntriesByIdsForTheImagesOfTheTiles() {
        de.paladinsinn.torg.dcis.data.model.Report stored = entity(UUID.randomUUID(), UUID.randomUUID());
        when(repository.findAllById(List.of(stored.getId()))).thenReturn(List.of(stored));

        assertThat(adapter.findByIds(List.of(stored.getId())))
                .extracting(de.paladinsinn.torg.dcis.domain.model.Report::getId).containsExactly(stored.getId());
    }

}
