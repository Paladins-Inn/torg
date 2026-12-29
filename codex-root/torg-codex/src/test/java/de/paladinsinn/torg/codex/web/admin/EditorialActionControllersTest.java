/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.servlet.View;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The page of the deletion of a record and the image fields of its form (ADR-025, ADR-042). */
class EditorialActionControllersTest {
    private static final String AREA = "factions";
    private static final UUID ID = new UUID(1, 1);
    private static final UUID STORED = new UUID(1, 2);
    private static final Field LOGO = new Field("logo", "Logo", Kind.IMAGE, false, true, false, List.of(), List.of(),
            null, false);
    private static final Field ICON = new Field("icon", "Icon", Kind.IMAGE, false, true, false, List.of(), List.of(),
            null, false);
    private static final Field NAME = new Field("name", "Name", Kind.TEXT, true, true, false, List.of(), List.of(),
            null, false);
    private static final EditorialCatalogException STALE = EditorialCatalogException.stale();

    private final EditorialCatalog catalog = mock(EditorialCatalog.class);
    private final ExtendedModelMap model = new ExtendedModelMap();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private EditorialDeletionController deletion;

    @BeforeEach
    void setUp() {
        EditorialChrome chromes = mock(EditorialChrome.class);
        when(chromes.of(anyString(), any(HttpServletRequest.class))).thenAnswer(call ->
                new EditorialViews.Chrome(call.getArgument(0), null, null, null));
        when(chromes.of(anyString(), any(), any(HttpServletRequest.class))).thenAnswer(call ->
                new EditorialViews.Chrome(call.getArgument(0), null, null, null));
        var pages = new EditorialActionPages(chromes);
        deletion = new EditorialDeletionController(catalog, pages);
        Map<String, Object> values = new HashMap<>(Map.of("logo", "/images/" + STORED));
        values.put("icon", null);
        when(catalog.read(AREA, ID)).thenReturn(new EditorialCatalog.Record(
                new EditorialCatalog.Summary(AREA, ID, "Syn"), values));
        when(catalog.fields(AREA, ID)).thenReturn(List.of(NAME, LOGO, ICON));
    }

    static Stream<Arguments> hidden() {
        return Stream.of(
                Arguments.of(EditorialCatalogException.notFound(), "admin/pages/catalogNotFound", 404),
                Arguments.of(EditorialCatalogException.denied("No."), "admin/pages/catalogDenied", 403),
                Arguments.of(EditorialCatalogException.unavailable(), "admin/pages/catalogUnavailable", 503));
    }

    @ParameterizedTest
    @MethodSource("hidden")
    void aFailureThatHidesTheRecordShowsItsOwnPage(final EditorialCatalogException failure, final String view,
                                                   final int status) {
        doThrow(failure).when(catalog).delete(AREA, ID);
        assertThat(deletion.delete(AREA, ID, model, request, response)).isEqualTo(view);

        assertThat(response.getStatus()).isEqualTo(status);

        when(catalog.read(AREA, ID)).thenThrow(failure);
        assertThat(deletion.confirm(AREA, ID, model, request, response)).isEqualTo(view);
    }

    @Test
    void aDeletionNeedsAConfirmationAndLeadsToTheList() {
        assertThat(deletion.confirm(AREA, ID, model, request, response)).isEqualTo("admin/pages/catalogDelete");
        var page = (EditorialViews.DeletePage) model.getAttribute("page");
        assertThat(page).returns("Syn", EditorialViews.DeletePage::name)
                .returns("/admin/catalog/factions/" + ID, EditorialViews.DeletePage::recordPath)
                .returns(null, EditorialViews.DeletePage::message);

        assertThat(deletion.delete(AREA, ID, model, request, response)).isEqualTo("redirect:/admin/catalog/factions");
        verify(catalog).delete(AREA, ID);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
    }

    @Test
    void aDeletionBesideASaveAsksAgain() {
        doThrow(STALE).when(catalog).delete(AREA, ID);

        assertThat(deletion.delete(AREA, ID, model, request, response)).isEqualTo("admin/pages/catalogDelete");

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(((EditorialViews.DeletePage) model.getAttribute("page")).message()).isEqualTo(STALE.getMessage());
        assertThat(EditorialActionPages.label("nowhere")).isEqualTo("nowhere");
    }

    @Test
    void theEditorShowsTheImageFieldsOfTheFormAndLinksTheDeletion() {
        Map<String, Object> saved = Map.of("logo", "/images/" + STORED);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>(Map.of("values.logo", List.of("/images/other")));
        var inputs = EditorialForms.inputs(List.of(LOGO, ICON), saved, form, Map.of(), Map.of(),
                (area, value) -> java.util.Optional.empty(), EditorialViews.Authoring.NONE);

        assertThat(inputs).extracting(EditorialViews.Input::kind).containsOnly("image");
        assertThat(inputs).extracting(EditorialViews.Input::value).containsExactly("/images/" + STORED, "");
        assertThat(EditorialForms.change(form, List.of(LOGO)).values()).isEmpty();
        assertThat(EditorialForms.controls(List.of(LOGO, NAME))).hasSize(1);

        assertThat(edit(ID, AREA, inputs)).returns("/admin/catalog/factions/" + ID + "/delete",
                EditorialViews.EditPage::deletePath).returns(true, EditorialViews.EditPage::hasImages)
                .returns(true, EditorialViews.EditPage::uploadsImages);
        assertThat(edit(null, AREA, inputs)).returns(null, EditorialViews.EditPage::deletePath)
                .returns(true, EditorialViews.EditPage::hasImages).returns(false, EditorialViews.EditPage::uploadsImages);
        assertThat(edit(ID, "spells", List.of())).returns(null, EditorialViews.EditPage::deletePath)
                .returns(false, EditorialViews.EditPage::hasImages).returns(false, EditorialViews.EditPage::uploadsImages);
        var issue = new EditorialCatalog.Issue("logo", "unknown-image", "Gone.");
        var marked = EditorialForms.mark(edit(ID, AREA, inputs), List.of(issue)).inputs();
        assertThat(marked).filteredOn(EditorialViews.Input::invalid).singleElement()
                .returns("field-logo", EditorialViews.Input::id)
                .satisfies(input -> assertThat(input.imageView("Syn").error()).isEqualTo("Gone."));
        assertThat(marked.getLast().imageView("Syn")).returns(null, view -> view.error())
                .returns("Icon of Syn", view -> view.alt());
    }

    private static EditorialViews.EditPage edit(final UUID id, final String area, final List<EditorialViews.Input> inputs) {
        return new EditorialViews.EditPage(null, area, "Area", id, "Syn", inputs, List.of(), false, null);
    }
}
