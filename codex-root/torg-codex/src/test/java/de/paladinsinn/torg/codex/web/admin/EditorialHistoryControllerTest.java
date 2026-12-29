/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.api.admin.EditorialAuthors;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery;
import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery.Change;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.persistence.history.web.ChangesView;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The fragments of the history in the editor use the labels of its fields and keep no answer in a cache (ADR-066). */
class EditorialHistoryControllerTest {
    private static final UUID ID = new UUID(1, 1);
    private static final Field SKILL = field("skill", "Skill", List.of(), false);
    private static final Field SKILLS = field("requiredSkills", "Required skills", List.of(SKILL), false);
    private static final Field SPELLS = field("spells", "Spells", List.of(), true);

    private final EditorialHistoryQuery history = mock(EditorialHistoryQuery.class);
    private final ExtendedModelMap model = new ExtendedModelMap();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private EditorialHistoryController controller;

    private static Field field(final String key, final String label, final List<Field> children, final boolean relation) {
        return new Field(key, label, Kind.TEXT, false, true, false, List.of(), children, null, relation);
    }

    @BeforeEach
    void setUp() {
        EditorialChrome chromes = mock(EditorialChrome.class);
        when(chromes.of(anyString(), any(HttpServletRequest.class))).thenAnswer(call ->
                new EditorialViews.Chrome(call.getArgument(0), null, null, null));
        controller = new EditorialHistoryController(history, mock(EditorialAuthors.class),
                new EditorialActionPages(chromes), mock(UserTime.class));
    }

    @Test
    void theChangesUseTheLabelsOfTheEditorAndTheNamesOfTheMembers() {
        when(history.changes("spell-lists", ID, 7)).thenReturn(new EditorialHistoryQuery.Changes(7,
                EditorialHistoryQuery.Kind.CHANGED, false, List.of(
                new Change(SKILLS, null, List.of(Map.of("skill", "SYN skill"))),
                new Change(SPELLS, null, List.of(Map.of("id", ID.toString(), "name", "SYN spell"))))));

        assertThat(controller.changes("spell-lists", ID, 7, model, request, response)).isEqualTo(ChangesView.VIEW);

        ChangesView view = (ChangesView) model.get("view");
        assertThat(view.previousKnown()).isFalse();
        assertThat(view.rows()).containsExactly(
                new ChangesView.Row("Required skills", List.of(), List.of("Skill: SYN skill")),
                new ChangesView.Row("Spells", List.of(), List.of("SYN spell")));
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(new EditorialChangeLabels(List.of(SKILLS)).field("unknown.child")).isEqualTo("unknown.child");
    }

    @Test
    void theFirstPageShowsForAPageOutOfRange() {
        when(history.revisions("spells", ID, 0, EditorialHistoryController.PAGE_SIZE))
                .thenReturn(new EditorialHistoryQuery.Revisions(List.of(), 0));

        assertThat(controller.revisions("spells", ID, -3, null, model, request, response)).isEqualTo(HistoryView.VIEW);
        assertThat(((HistoryView) model.get("view")).rows()).isEmpty();
    }

    @Test
    void aFailureShowsThePageOfTheEditor() {
        when(history.revisions(any(), any(), anyInt(), anyInt())).thenThrow(EditorialCatalogException.unavailable());
        when(history.changes(any(), any(), anyLong())).thenThrow(EditorialCatalogException.notFound());

        assertThat(controller.revisions("spells", ID, 1, null, model, request, response))
                .isEqualTo("admin/pages/catalogUnavailable");
        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(controller.changes("spells", ID, 7, model, request, response))
                .isEqualTo("admin/pages/catalogNotFound");
        assertThat(response.getStatus()).isEqualTo(404);
    }
}
