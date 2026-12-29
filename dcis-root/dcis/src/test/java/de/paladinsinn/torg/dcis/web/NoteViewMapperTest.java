/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.NoteFormInput;
import de.paladinsinn.torg.dcis.web.model.Option;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;

import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.HANDLER;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.HOME;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.NOTE_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.NOW;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.ORGA;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.OTHER;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.note;
import static org.assertj.core.api.Assertions.assertThat;

/** The view models of the pages of the notes to operatives. */
class NoteViewMapperTest {
    private final MessageLocalizer t = ReportsWebFixtures.localizer();
    private final Frame frame = ReportsWebFixtures.frame(t, true);
    private NoteViewMapper mapper;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        mapper = new NoteViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.properties(),
                ReportsWebFixtures.history());
    }

    @Test
    void aTileNamesTheFactionsAndTheValidity() {
        var tile = mapper.tile(frame, note());

        assertThat(tile.url()).isEqualTo("/ctx/notes-to-operatives/" + NOTE_ID);
        assertThat(tile.factions()).containsExactly("Delphi Council", "Tpi");
        assertThat(tile.validity()).contains("–");
        assertThat(tile.deleted()).isFalse();
    }

    @Test
    void aFilteredMiddlePageLinksBothNeighbours() {
        var view = mapper.list(frame, new NoteToOperativesFilter("a b", true), ORGA,
                new Page<>(List.of(note()), 1, 12, 30));

        assertThat(view.paging().previousUrl()).isEqualTo("/ctx/notes-to-operatives?q=a%20b&includeDeleted=true&page=1");
        assertThat(view.paging().nextUrl()).contains("page=3");
        assertThat(view.canCreate()).isTrue();
        assertThat(view.mayIncludeDeleted()).isTrue();
    }

    @Test
    void anUnfilteredSinglePageHasNoNeighboursAndAHandlerCanNotCreate() {
        var view = mapper.list(frame, NoteToOperativesFilter.all(), HANDLER, new Page<>(List.of(), 0, 12, 0));

        assertThat(view.paging().previousUrl()).isNull();
        assertThat(view.paging().nextUrl()).isNull();
        assertThat(view.canCreate()).isFalse();
        assertThat(view.mayIncludeDeleted()).isFalse();
    }

    @Test
    void theOrgaSeesTheInternalNoteAndCanAssignFurtherFactions() {
        NoteToOperatives onlyHome = note().toBuilder().clearFactions().faction(HOME).build();

        var view = mapper.detail(frame, onlyHome, ORGA, List.of());

        assertThat(view.internalNote()).isEqualTo("Secret plan");
        assertThat(view.canEdit()).isTrue();
        assertThat(view.assignable()).extracting(Option::value).containsExactly(OTHER);
        assertThat(view.deleted()).isNull();
        assertThat(view.reportsUrl()).isEqualTo("/ctx/notes-to-operatives/" + NOTE_ID + "/reports");
    }

    @Test
    void aHandlerSeesNeitherTheInternalNoteNorTheManagementActions() {
        var view = mapper.detail(frame, note(), HANDLER, List.of());

        assertThat(view.internalNote()).isNull();
        assertThat(view.canEdit()).isFalse();
        assertThat(view.assignable()).isEmpty();
    }

    @Test
    void aDeletedNoteCanNotBeAssignedFurther() {
        NoteToOperatives deleted = note().delete(Clock.fixed(NOW.toInstant(), ZoneOffset.UTC));

        var view = mapper.detail(frame, deleted, ORGA, List.of("Oops"));

        assertThat(view.deleted()).isNotNull();
        assertThat(view.errors()).containsExactly("Oops");
        assertThat(view.assignable()).isEmpty();
    }

    @Test
    void theCreateFormShowsTheDraftAndTheEditFormTheStoredNote() {
        var create = mapper.form(frame, null, null, note().toBuilder().version(null).build(), List.of());

        assertThat(create.create()).isTrue();
        assertThat(create.action()).isEqualTo("/ctx/notes-to-operatives/new");
        assertThat(create.historyEntry()).isEqualTo("Created entry");
        assertThat(create.historyUrl()).isNull();
        assertThat(create.period()).isEqualTo("P1M");
        assertThat(create.publishDate()).isEqualTo("2026-12-01");

        var edit = mapper.form(frame, note(), null, null, List.of());
        assertThat(edit.historyEntry()).isEqualTo("Modified entry");
        assertThat(edit.factions()).allMatch(Option::selected);
        assertThat(edit.historyUrl()).isEqualTo("/ctx/notes-to-operatives/" + NOTE_ID + "/history");

        assertThat(edit.shownPublishDate()).isEqualTo(note().getPublishDate().toInstant().toString());
        assertThat(edit.shownFactions()).containsExactlyElementsOf(note().getFactions());
        assertThat(create.shownPublishDate()).isNull();
        assertThat(create.shownFactions()).isEmpty();
    }

    @Test
    void submittedValuesWinAfterAnError() {
        var view = mapper.form(frame, note(), new NoteFormInput("Typed", List.of(OTHER), "d", "i", "p", "s", "P2W",
                "My entry", null), null, List.of("Oops"));
        var noFactions = mapper.form(frame, note(), new NoteFormInput("Typed", null, "d", "i", "p", "s", "P2W",
                "My entry", null), null, List.of());

        assertThat(view.name()).isEqualTo("Typed");
        assertThat(view.historyEntry()).isEqualTo("My entry");
        assertThat(view.factions()).filteredOn(Option::selected).extracting(Option::value).containsExactly(OTHER);
        assertThat(view.errors()).containsExactly("Oops");
        assertThat(noFactions.factions()).noneMatch(Option::selected);
        assertThat(noFactions.shownFactions()).isEmpty();
        // A refused form keeps what it showed at first.
        var kept = mapper.form(frame, note(), new NoteFormInput("Typed", List.of(OTHER), "d", "i", "p", "s", "P2W",
                "My entry", "2026-01-01T00:00:00Z", List.of("old"), null, null, null, null), null, List.of());
        assertThat(kept.shownPublishDate()).isEqualTo("2026-01-01T00:00:00Z");
        assertThat(kept.shownFactions()).containsExactly("old");
    }

    @Test
    void theNoteTileShowsTheTitleImageOnlyWhenSet() {
        assertThat(mapper.tile(frame, note().toBuilder().imageUrl("/images/x").build()).imageSrc())
                .isEqualTo("/ctx/images/x");
        assertThat(mapper.tile(frame, note()).imageSrc()).isNull();
    }
}
