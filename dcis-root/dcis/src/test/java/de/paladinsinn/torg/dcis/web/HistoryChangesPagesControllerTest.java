/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.persistence.history.web.ChangesView;
import de.paladinsinn.torg.dcis.api.dto.HistoryChangesDto;
import de.paladinsinn.torg.dcis.api.mapper.HistoryApiMapperImpl;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.BriefingQuery;
import de.paladinsinn.torg.dcis.application.port.in.DebriefQuery;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChangeQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChanges;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeQuery;
import de.paladinsinn.torg.dcis.application.port.in.ReportQuery;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Each data object leads to the changes of its own history entries; what the reader may not see answers 404 (ADR-066). */
class HistoryChangesPagesControllerTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID ENTRY = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final OperativeCaller ADMIN = new OperativeCaller("admin", Set.of("ADMIN"));

    private final OperativeQuery operatives = mock(OperativeQuery.class);
    private final FactionQuery factionQuery = mock(FactionQuery.class);
    private final MissionQuery missions = mock(MissionQuery.class);
    private final BriefingQuery briefings = mock(BriefingQuery.class);
    private final DebriefQuery debriefs = mock(DebriefQuery.class);
    private final ReportQuery reports = mock(ReportQuery.class);
    private final NoteToOperativesQuery notes = mock(NoteToOperativesQuery.class);
    private final ArbitrationQuery arbitrations = mock(ArbitrationQuery.class);
    private final HistoryChangeQuery query = mock(HistoryChangeQuery.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final Authentication user = mock(Authentication.class);
    private final ExtendedModelMap model = new ExtendedModelMap();
    private final HistoryChangesPagesController controller = new HistoryChangesPagesController(operatives, factionQuery,
            missions, briefings, debriefs, reports, notes, arbitrations, query, callers,
            new Factions(mock(CatalogReferencePort.class), "delphi-council"), TestLocalizer.create(), mock(UserTime.class));

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        when(callers.from(user)).thenReturn(ADMIN);
        when(query.changes(any(), any(), any())).thenReturn(Optional.empty());
    }

    private void leadsTo(final HistoryOwner owner, final Function<HistoryChangesPagesController, String> request) {
        assertNotFound(request);
        when(query.changes(owner, ENTRY, ADMIN)).thenReturn(Optional.of(new HistoryChanges(ENTRY, false, false,
                List.of(new HistoryChanges.Change("name", "SYN A", "SYN B")), Map.of())));

        assertThat(request.apply(controller)).isEqualTo("torg/history/changes");

        ChangesView view = (ChangesView) model.get("view");
        assertThat(view.previousKnown()).isFalse();
        assertThat(view.rows()).containsExactly(new ChangesView.Row("Name", List.of("SYN A"), List.of("SYN B")));
    }

    private void assertNotFound(final Function<HistoryChangesPagesController, String> request) {
        assertThatThrownBy(() -> request.apply(controller)).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");
    }

    @Test
    void anOperative() {
        Operative operative = Operative.builder().id(ID).owner(ENTRY).build();
        when(operatives.findByIdForRequest(ID, "f")).thenReturn(Optional.of(operative));
        leadsTo(HistoryOwner.of(operative), pages -> pages.operative(ID, ENTRY, "f", user, model));
        assertNotFound(pages -> pages.operative(ENTRY, ENTRY, "f", user, model));
    }

    @Test
    void aFaction() {
        Faction faction = Faction.builder().id(ID).build();
        when(factionQuery.findBySlug("syn")).thenReturn(Optional.of(faction));
        leadsTo(HistoryOwner.of(faction), pages -> pages.faction("syn", ENTRY, user, model));
    }

    @Test
    void aMission() {
        Mission mission = Mission.builder().id(ID).build();
        when(missions.findByIdForRequest(ID, "f", true, ADMIN)).thenReturn(Optional.of(mission));
        leadsTo(HistoryOwner.of(mission), pages -> pages.mission(ID, ENTRY, "f", user, model));
    }

    @Test
    void aBriefingAndItsDebrief() {
        Briefing briefing = Briefing.builder().id(ENTRY).commander(ID).build();
        when(briefings.findByIdForRequest(ENTRY, "f", true, ADMIN)).thenReturn(Optional.of(briefing));
        leadsTo(HistoryOwner.of(briefing), pages -> pages.briefing(ENTRY, ENTRY, "f", user, model));

        Debrief debrief = Debrief.builder().id(ID).briefing(ENTRY).build();
        when(debriefs.findByIdForRequest(ID, "f", true, ADMIN)).thenReturn(Optional.of(debrief));
        leadsTo(HistoryOwner.of(debrief, briefing), pages -> pages.debrief(ID, ENTRY, "f", user, model));
    }

    @Test
    void aReport() {
        Report report = Report.builder().id(ID).commander(ENTRY).build();
        when(reports.findByIdForRequest(ID, "f", true, ADMIN)).thenReturn(Optional.of(report));
        leadsTo(HistoryOwner.of(report), pages -> pages.report(ID, ENTRY, "f", user, model));
    }

    @Test
    void aNoteToOperatives() {
        NoteToOperatives note = NoteToOperatives.builder().id(ID).build();
        when(notes.findByIdForRequest(ID, "f", true, ADMIN)).thenReturn(Optional.of(note));
        leadsTo(HistoryOwner.of(note), pages -> pages.note(ID, ENTRY, "f", user, model));
    }

    @Test
    void anArbitration() {
        Arbitration arbitration = Arbitration.builder().id(ID).build();
        when(arbitrations.findById(ID, true, ADMIN)).thenReturn(Optional.of(arbitration));
        leadsTo(HistoryOwner.of(arbitration), pages -> pages.arbitration(ID, ENTRY, user, model));
    }

    /** A former value that the reader may not see is not shown as empty, in the page and in the REST API (ADR-066). */
    @Test
    void aHiddenFormerValueSaysSo() {
        HistoryChanges changes = new HistoryChanges(ENTRY, false, true, List.of(
                new HistoryChanges.Change("name", null, "SYN", true), new HistoryChanges.Change("description", null, "SYN")),
                Map.of());
        HistoryChangesPagesController.render(changes, TestLocalizer.create(), mock(UserTime.class),
                new Factions(mock(CatalogReferencePort.class), "delphi-council"), model);

        assertThat(((ChangesView) model.get("view")).rows()).extracting(ChangesView.Row::before)
                .containsExactly(List.of("not shown"), List.of());
        assertThat(new HistoryApiMapperImpl().toChangesDto(changes).changes())
                .extracting(HistoryChangesDto.Change::beforeHidden).containsExactly(true, null);
    }
}
