/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialDisplayNames;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Outcomes of the display-name page (FR-017, FR-018) with the shared rules mocked: the saved message, a rejected
 * proposal shown only in its own row, and the not-found, denied, and unavailable pages, which never echo the draft.
 */
class EditorialDisplayNameControllerTest {
    private static final UUID SELF = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID THIRD = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final EditorialDisplayNames.Editor ME = new EditorialDisplayNames.Editor(SELF, "Me", true);
    private static final EditorialDisplayNames.Editor COLLEAGUE = new EditorialDisplayNames.Editor(OTHER, "Colleague",
            false);
    private static final EditorialDisplayNames.Editor THIRD_EDITOR = new EditorialDisplayNames.Editor(THIRD, "Third",
            false);

    private EditorialDisplayNames names;
    private EditorialDisplayNameController controller;
    private ExtendedModelMap model;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        names = mock(EditorialDisplayNames.class);
        EditorialChrome chromes = mock(EditorialChrome.class);
        when(chromes.of(anyString(), any(HttpServletRequest.class))).thenAnswer(invocation ->
                new EditorialViews.Chrome(invocation.getArgument(0), null, null, null));
        controller = new EditorialDisplayNameController(names, chromes);
        model = new ExtendedModelMap();
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @Test
    void aSavedNameIsConfirmed() {
        when(names.editors()).thenReturn(List.of(ME, COLLEAGUE));

        assertThat(controller.editors("1", model, request, response)).isEqualTo("admin/pages/editors");

        var page = (EditorialViews.EditorsPage) model.getAttribute("page");
        assertThat(page.message()).isEqualTo(new EditorialViews.Message("success", "The display name was saved.",
                List.of()));
        assertThat(page.self()).isEqualTo(new EditorialViews.EditorRow(SELF, "Me", true, "Me", null));
        assertThat(page.others()).containsExactly(new EditorialViews.EditorRow(OTHER, "Colleague", false, "Colleague",
                null));
    }

    @Test
    void thePageFailsClosedWhenTheEditorsCannotBeRead() {
        when(names.editors()).thenThrow(EditorialCatalogException.unavailable());

        assertThat(controller.editors(null, model, request, response)).isEqualTo("admin/pages/catalogUnavailable");

        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(model.getAttribute("page")).isEqualTo(new EditorialViews.Chrome("Temporarily unavailable", null,
                null, null));
    }

    @Test
    void aBlankProposalIsShownEmptyOnlyInItsOwnRow() {
        when(names.rename(OTHER, null)).thenThrow(EditorialCatalogException.invalid(List.of(
                new EditorialCatalog.Issue("displayName", "required", "Enter a display name."))));
        when(names.editors()).thenReturn(List.of(ME, COLLEAGUE, THIRD_EDITOR));

        assertThat(controller.rename(OTHER, null, model, request, response)).isEqualTo("admin/pages/editors");

        assertThat(response.getStatus()).isEqualTo(422);
        var page = (EditorialViews.EditorsPage) model.getAttribute("page");
        assertThat(page.self().value()).isEqualTo("Me");
        assertThat(page.others()).containsExactly(
                new EditorialViews.EditorRow(OTHER, "Colleague", false, "", "Enter a display name."),
                new EditorialViews.EditorRow(THIRD, "Third", false, "Third", null));
    }

    @Test
    void aDuplicateProposalIsShownAgainInTheOwnRow() {
        when(names.rename(SELF, "Colleague")).thenThrow(EditorialCatalogException.invalid(List.of(
                new EditorialCatalog.Issue("displayName", "duplicate", "The name is taken."))));
        when(names.editors()).thenReturn(List.of(ME, COLLEAGUE));

        assertThat(controller.rename(SELF, "Colleague", model, request, response)).isEqualTo("admin/pages/editors");

        var page = (EditorialViews.EditorsPage) model.getAttribute("page");
        assertThat(page.self()).isEqualTo(new EditorialViews.EditorRow(SELF, "Me", true, "Colleague",
                "The name is taken."));
        assertThat(page.message().text()).isEqualTo("The change is invalid.");
    }

    @Test
    void anInvalidProposalWhoseEditorsAreGoneMeanwhileIsNotFound() {
        when(names.rename(OTHER, "Dup")).thenThrow(EditorialCatalogException.invalid(List.of()));
        when(names.editors()).thenThrow(EditorialCatalogException.notFound());

        assertThat(controller.rename(OTHER, "Dup", model, request, response)).isEqualTo("admin/pages/catalogNotFound");

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(model.getAttribute("page")).isEqualTo(new EditorialViews.Chrome("Not found", null, null, null));
    }

    @Test
    void aForeignRenameByANonChiefEditorIsDenied() {
        when(names.rename(OTHER, "New")).thenThrow(EditorialCatalogException.denied("Only the chief editor."));

        assertThat(controller.rename(OTHER, "New", model, request, response)).isEqualTo("admin/pages/catalogDenied");

        assertThat(response.getStatus()).isEqualTo(403);
    }
}
