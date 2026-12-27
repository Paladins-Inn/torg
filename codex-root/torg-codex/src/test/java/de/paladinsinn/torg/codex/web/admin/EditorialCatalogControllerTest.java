/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.application.port.in.EditorialPreview;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.servlet.View;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Outcomes of the editorial admin pages (ADR-025, ADR-026, ADR-034) with the shared rules mocked: previews in the
 * page, as htmx fragment and in a separate never-cached window, stale and lost saves, searches without JavaScript,
 * option and link pages, and the fail-closed answers when a record is lost or permissions cannot be checked.
 */
class EditorialCatalogControllerTest {
    private static final String AREA = "spells";
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID MEMBER = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID SELECTED = UUID.fromString("00000000-0000-0000-0000-00000000000c");
    private static final String EDIT = "admin/pages/catalogEdit";
    private static final String NOT_FOUND = "admin/pages/catalogNotFound";
    private static final String DENIED = "admin/pages/catalogDenied";
    private static final String UNAVAILABLE = "admin/pages/catalogUnavailable";
    private static final String PREVIEW_FRAGMENT = "admin/fragments/editorialPreview";
    private static final String PREVIEW_WINDOW = "admin/pages/previewWindow";
    private static final String PROBLEM_FRAGMENT = "admin/fragments/editorialRelationshipProblem";
    private static final Field TITLE = new Field("title", "Title", Kind.TEXT, true, true, false, List.of(), List.of(),
            null, false);
    private static final Field LISTS = new Field("lists", "Lists", Kind.REFERENCE, false, true, true, List.of(),
            List.of(), "spell-lists", true);
    private static final EditorialCatalog.Record RECORD = new EditorialCatalog.Record(
            new EditorialCatalog.Summary(AREA, ID, "Fireball"), 7L, Map.of("title", "Fireball"));
    private static final EditorialPreview.Rendering RENDERING = new EditorialPreview.Rendering(
            EditorialPreview.Visibility.READABLE, List.of("free"), List.of(new EditorialPreview.Ownership("TORG-1",
            "Core Rules", true)), List.of(new EditorialPreview.Section("Title", null, "Fireball")));
    private static final EditorialCatalogException TITLE_REQUIRED = EditorialCatalogException.invalid(List.of(
            new EditorialCatalog.Issue("title", "required", "Title is required.")));

    private EditorialCatalog catalog;
    private EditorialPreview previews;
    private EditorialCatalogController controller;
    private ExtendedModelMap model;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        catalog = mock(EditorialCatalog.class);
        previews = mock(EditorialPreview.class);
        EditorialChrome chromes = mock(EditorialChrome.class);
        when(chromes.of(anyString(), any(HttpServletRequest.class))).thenAnswer(invocation ->
                new EditorialViews.Chrome(invocation.getArgument(0), null, null, null));
        when(chromes.of(anyString(), any(), any(HttpServletRequest.class))).thenAnswer(invocation ->
                new EditorialViews.Chrome(invocation.getArgument(0), null, null, null));
        when(catalog.choices(any(), any())).thenReturn(new EditorialCatalog.Page(List.of(), null));
        controller = new EditorialCatalogController(catalog, previews, chromes);
        model = new ExtendedModelMap();
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @Test
    void theAdminHomeOpensTheSpells() {
        assertThat(controller.home()).isEqualTo("redirect:/admin/catalog/" + CatalogArea.SPELL.slug());
    }

    @Test
    void aSearchWithMoreHitsLinksTheNextPageWithTheEncodedQuery() {
        when(catalog.search(AREA, "fire ball", 0, EditorialCatalog.DEFAULT_PAGE_SIZE)).thenReturn(
                new EditorialCatalog.Page(List.of(new EditorialCatalog.Summary(AREA, ID, "Fireball")), 25));

        assertThat(controller.list(AREA, "fire ball", -3, model, request, response))
                .isEqualTo("admin/pages/catalogList");

        var page = (EditorialViews.ListPage) model.getAttribute("page");
        assertThat(page.nextPath()).isEqualTo("/admin/catalog/spells?q=fire%20ball&offset=25");
        assertThat(page.hits()).containsExactly(new EditorialViews.Hit(ID, "Fireball", "/admin/catalog/spells/" + ID));
    }

    @Test
    void aSearchWithoutAuthorizationServiceFailsClosed() {
        when(catalog.search(AREA, null, 0, EditorialCatalog.DEFAULT_PAGE_SIZE))
                .thenThrow(EditorialCatalogException.unavailable());

        assertThat(controller.list(AREA, null, 0, model, request, response)).isEqualTo(UNAVAILABLE);

        assertThat(response.getStatus()).isEqualTo(503);
    }

    @Test
    void aSaveWithoutAuthorizationServiceFailsClosedWithoutTheDraft() {
        when(catalog.fields(AREA, ID)).thenReturn(List.of(TITLE));
        when(catalog.read(AREA, ID)).thenReturn(RECORD);
        when(catalog.update(eq(AREA), eq(ID), eq(3L), any())).thenThrow(EditorialCatalogException.unavailable());

        assertThat(controller.save(AREA, ID, form("revision", "3", "values.title", "Secret"), model, request,
                response)).isEqualTo(UNAVAILABLE);

        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(model.getAttribute("page")).isEqualTo(new EditorialViews.Chrome("Temporarily unavailable", null,
                null, null));
    }

    @Test
    void aCreationWithoutAuthorizationServiceFailsClosedWithoutTheDraft() {
        when(catalog.fields(AREA, null)).thenReturn(List.of(TITLE));
        when(catalog.create(eq(AREA), any())).thenThrow(EditorialCatalogException.unavailable());

        assertThat(controller.create(AREA, form("values.title", "Secret draft"), model, request, response))
                .isEqualTo(UNAVAILABLE);

        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(model.getAttribute("page")).isEqualTo(new EditorialViews.Chrome("Temporarily unavailable", null,
                null, null));
    }

    @Test
    void anHtmxCreationPreviewAnswersTheFragmentWithTheSimulatedOwnership() {
        when(catalog.fields(AREA, null)).thenReturn(List.of(TITLE));
        when(previews.preview(eq(AREA), isNull(), any(), any())).thenReturn(RENDERING);

        assertThat(controller.previewCreation(AREA, form("values.title", "Fireball", "preview.owned", "TORG-1"),
                "true", model, request, response)).isEqualTo(PREVIEW_FRAGMENT);

        var preview = (EditorialViews.Preview) model.getAttribute("preview");
        assertThat(preview.visibility()).isEqualTo("READABLE");
        assertThat(preview.ownerships()).containsExactly(new EditorialViews.Option("TORG-1", "Core Rules (TORG-1)",
                true));
        assertThat(preview.sections()).containsExactly(new EditorialViews.Section("Title", null, "Fireball"));
        ArgumentCaptor<EditorialCatalog.Change> change = ArgumentCaptor.forClass(EditorialCatalog.Change.class);
        verify(previews).preview(eq(AREA), isNull(), change.capture(), eq(Set.of("TORG-1")));
        assertThat(change.getValue().values()).as("the ownership switches are never part of the change")
                .containsOnlyKeys("title");
    }

    @Test
    void aNativeCreationPreviewShowsTheFormWithTheDraftAndThePreviewTab() {
        when(catalog.fields(AREA, null)).thenReturn(List.of(TITLE));
        when(previews.preview(eq(AREA), isNull(), any(), any())).thenReturn(RENDERING);

        assertThat(controller.previewCreation(AREA, form("values.title", "Fireball"), null, model, request, response))
                .isEqualTo(EDIT);

        var page = (EditorialViews.EditPage) model.getAttribute("page");
        assertThat(page.creating()).isTrue();
        assertThat(page.name()).isEqualTo("New Spell");
        assertThat(page.previewActive()).isTrue();
        assertThat(page.inputs().getFirst().value()).isEqualTo("Fireball");
    }

    @Test
    void aRefusedCreationPreviewMarksTheControlAndAnswersTheSharedStatus() {
        when(catalog.fields(AREA, null)).thenReturn(List.of(TITLE));
        when(previews.preview(eq(AREA), isNull(), any(), any())).thenThrow(TITLE_REQUIRED);

        assertThat(controller.previewCreation(AREA, form("values.title", " "), null, model, request, response))
                .isEqualTo(EDIT);

        assertThat(response.getStatus()).isEqualTo(422);
        var page = (EditorialViews.EditPage) model.getAttribute("page");
        assertThat(page.preview().visibility()).isEqualTo("UNAVAILABLE");
        assertThat(page.preview().problems()).containsExactly("title: Title is required.");
        assertThat(page.inputs().getFirst().problems()).containsExactly("Title is required.");
    }

    @Test
    void aCreationPreviewOfAnUnknownCategoryShowsNoDraft() {
        when(catalog.fields(AREA, null)).thenThrow(EditorialCatalogException.notFound());

        assertThat(controller.previewCreation(AREA, form("values.title", "Secret"), null, model, request, response))
                .isEqualTo(NOT_FOUND);

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(model.getAttribute("preview")).isNull();
    }

    @Test
    void aCreationPreviewWhoseFormIsNoLongerAllowedIsDenied() {
        when(catalog.fields(AREA, null)).thenReturn(List.of(TITLE))
                .thenThrow(EditorialCatalogException.denied("Not allowed."));
        when(previews.preview(eq(AREA), isNull(), any(), any())).thenReturn(RENDERING);

        assertThat(controller.previewCreation(AREA, form("values.title", "Fireball"), null, model, request, response))
                .isEqualTo(DENIED);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(model.getAttribute("page")).isEqualTo(new EditorialViews.Chrome("Not allowed", null, null, null));
    }

    @Test
    void theCreationPreviewWindowIsNeverCached() {
        when(catalog.fields(AREA, null)).thenReturn(List.of(TITLE));
        when(previews.preview(eq(AREA), isNull(), any(), any())).thenReturn(RENDERING);

        assertThat(controller.previewCreationWindow(AREA, form("values.title", "Fireball"), model, request, response))
                .isEqualTo(PREVIEW_WINDOW);

        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        var window = (EditorialViews.PreviewWindow) model.getAttribute("page");
        assertThat(window.chrome().title()).isEqualTo("Preview");
        assertThat(window.preview().visibility()).isEqualTo("READABLE");
    }

    @Test
    void thePreviewWindowFailsClosedWhenPermissionsCannotBeChecked() {
        when(catalog.fields(AREA, null)).thenThrow(EditorialCatalogException.unavailable());

        assertThat(controller.previewCreationWindow(AREA, form("values.title", "Secret"), model, request, response))
                .isEqualTo(UNAVAILABLE);

        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(model.getAttribute("page")).isInstanceOf(EditorialViews.Chrome.class);
    }

    @Test
    void aRefusedRecordPreviewWindowShowsTheSafeReasons() {
        when(catalog.fields(AREA, ID)).thenReturn(List.of(TITLE));
        when(catalog.read(AREA, ID)).thenReturn(RECORD);
        when(previews.preview(eq(AREA), eq(ID), any(), any())).thenThrow(TITLE_REQUIRED);

        assertThat(controller.previewWindow(AREA, ID, form("values.title", ""), model, request, response))
                .isEqualTo(PREVIEW_WINDOW);

        assertThat(response.getStatus()).isEqualTo(422);
        var window = (EditorialViews.PreviewWindow) model.getAttribute("page");
        assertThat(window.preview().problems()).containsExactly("title: Title is required.");
        assertThat(window.preview().fields()).containsExactly(new EditorialViews.FieldProblem("field-title",
                "Title is required."));
    }

    @Test
    void aSaveWithoutOrWithAMalformedRevisionIsStaleAndKeepsTheDraft() {
        when(catalog.read(AREA, ID)).thenReturn(RECORD);
        when(catalog.fields(AREA, ID)).thenReturn(List.of(TITLE));

        assertThat(controller.save(AREA, ID, form("values.title", "Draft"), model, request, response)).isEqualTo(EDIT);
        var missing = (EditorialViews.EditPage) model.getAttribute("page");
        assertThat(response.getStatus()).isEqualTo(412);
        assertThat(missing.revision()).as("the current revision when none was posted").isEqualTo("7");
        assertThat(missing.messages().getFirst().text()).isEqualTo(EditorialCatalogException.stale().getMessage());
        assertThat(missing.inputs().getFirst().value()).isEqualTo("Draft");

        var malformedModel = new ExtendedModelMap();
        controller.save(AREA, ID, form("revision", "abc", "values.title", "Draft"), malformedModel, request,
                new MockHttpServletResponse());
        assertThat(((EditorialViews.EditPage) malformedModel.getAttribute("page")).revision()).isEqualTo("abc");
        verify(catalog, never()).update(any(), any(), org.mockito.ArgumentMatchers.anyLong(), any());
    }

    @Test
    void aConflictingSaveOfARecordThatIsGoneMeanwhileShowsNoDraft() {
        when(catalog.fields(AREA, ID)).thenReturn(List.of(TITLE));
        when(catalog.read(AREA, ID)).thenReturn(RECORD).thenThrow(EditorialCatalogException.notFound());
        when(catalog.update(eq(AREA), eq(ID), eq(3L), any())).thenThrow(EditorialCatalogException.conflict(List.of()));

        assertThat(controller.save(AREA, ID, form("revision", "3", "values.title", "Secret"), model, request,
                response)).isEqualTo(NOT_FOUND);

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(model.getAttribute("page")).isEqualTo(new EditorialViews.Chrome("Not found", null, null, null));
    }

    @Test
    void aNativeRecordPreviewWithoutRevisionUsesTheCurrentOne() {
        when(catalog.fields(AREA, ID)).thenReturn(List.of(TITLE));
        when(catalog.read(AREA, ID)).thenReturn(RECORD);
        when(previews.preview(eq(AREA), eq(ID), any(), any())).thenReturn(RENDERING);

        assertThat(controller.preview(AREA, ID, form("values.title", "Draft"), null, model, request, response))
                .isEqualTo(EDIT);

        var page = (EditorialViews.EditPage) model.getAttribute("page");
        assertThat(page.revision()).isEqualTo("7");
        assertThat(page.previewActive()).isTrue();
        assertThat(page.inputs().getFirst().value()).isEqualTo("Draft");
    }

    @Test
    void aRecordPreviewOfARecordThatIsGoneMeanwhileShowsNoDraft() {
        when(catalog.fields(AREA, ID)).thenReturn(List.of(TITLE));
        when(catalog.read(AREA, ID)).thenReturn(RECORD).thenThrow(EditorialCatalogException.notFound());
        when(previews.preview(eq(AREA), eq(ID), any(), any())).thenReturn(RENDERING);

        assertThat(controller.preview(AREA, ID, form("values.title", "Secret"), null, model, request, response))
                .isEqualTo(NOT_FOUND);

        assertThat(response.getStatus()).isEqualTo(404);
    }

    @Test
    void aCreationSearchWithoutJavaScriptPagesTheEligibleRecords() {
        when(catalog.fields(AREA, null)).thenReturn(List.of(LISTS));
        when(catalog.choices(eq(AREA), any())).thenReturn(new EditorialCatalog.Page(List.of(
                new EditorialCatalog.Summary("spell-lists", MEMBER, "List B")), 50));

        assertThat(controller.searchCreation(AREA, form("relationships.lists.present", "",
                "relationships.lists.offset", "25"), model, request, response)).isEqualTo(EDIT);

        ArgumentCaptor<EditorialCatalog.ChoiceQuery> query = ArgumentCaptor.forClass(EditorialCatalog.ChoiceQuery.class);
        verify(catalog).choices(eq(AREA), query.capture());
        assertThat(query.getValue()).isEqualTo(new EditorialCatalog.ChoiceQuery(EditorialCatalog.Purpose.RELATIONSHIP,
                null, "lists", null, 25, EditorialCatalog.DEFAULT_PAGE_SIZE));
        var input = ((EditorialViews.EditPage) model.getAttribute("page")).inputs().getFirst();
        assertThat(input.options()).containsExactly(new EditorialViews.Option(MEMBER.toString(), "List B", false));
        assertThat(input.relation()).isEqualTo(new EditorialViews.Relation(false, null, 50,
                "/admin/catalog/spells/relations"));
    }

    @Test
    void aCreationSearchOutsideTheEditorsScopeIsDenied() {
        when(catalog.fields(AREA, null)).thenThrow(EditorialCatalogException.denied("Not allowed."));

        assertThat(controller.searchCreation(AREA, form("relationships.lists.q", "x"), model, request, response))
                .isEqualTo(DENIED);

        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void aSelectedRecordWhosePermissionsCannotBeCheckedFailsClosed() {
        when(catalog.fields(AREA, null)).thenReturn(List.of(LISTS));
        when(catalog.read("spell-lists", SELECTED)).thenThrow(EditorialCatalogException.unavailable());

        assertThat(controller.searchCreation(AREA, form("relationships.lists.present", "",
                "relationships.lists.selected", SELECTED.toString()), model, request, response)).isEqualTo(UNAVAILABLE);

        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(model.getAttribute("page")).isInstanceOf(EditorialViews.Chrome.class);
    }

    @Test
    void aRecordSearchWithoutRevisionUsesTheCurrentOneAndALostRecordFailsClosed() {
        when(catalog.fields(AREA, ID)).thenReturn(List.of(TITLE));
        when(catalog.read(AREA, ID)).thenReturn(RECORD).thenThrow(EditorialCatalogException.unavailable());

        assertThat(controller.search(AREA, ID, form("values.title", "Draft"), model, request, response))
                .isEqualTo(EDIT);
        assertThat(((EditorialViews.EditPage) model.getAttribute("page")).revision()).isEqualTo("7");

        var lostResponse = new MockHttpServletResponse();
        assertThat(controller.search(AREA, ID, form("values.title", "Draft"), new ExtendedModelMap(), request,
                lostResponse)).isEqualTo(UNAVAILABLE);
        assertThat(lostResponse.getStatus()).isEqualTo(503);
    }

    @Test
    void publicationOptionsNameTheCodexIdAndAMalformedOffsetStartsAtTheBeginning() {
        var publication = new Field("publication", "Publication", Kind.REFERENCE, true, true, false, List.of(),
                List.of(), "publications", false);
        when(catalog.fields(AREA, ID)).thenReturn(List.of(publication));
        when(catalog.choices(eq(AREA), any())).thenReturn(new EditorialCatalog.Page(List.of(
                new EditorialCatalog.Summary("publications", MEMBER, "Core Rules", "TORG-1")), null));

        assertThat(controller.options(AREA, "publication", ID, "core", "abc", model, response))
                .isEqualTo("admin/fragments/editorialOptions");

        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(model.getAttribute("options")).isEqualTo(new EditorialViews.Options(List.of(
                new EditorialViews.Option("TORG-1", "Core Rules (TORG-1)", false)), null));
        verify(catalog).choices(AREA, new EditorialCatalog.ChoiceQuery(EditorialCatalog.Purpose.RELATIONSHIP, ID,
                "publication", "core", 0, EditorialCatalog.DEFAULT_PAGE_SIZE));
    }

    @Test
    void optionsOfReadOnlyOrNonReferenceFieldsAreRefused() {
        var readOnly = new Field("group", "Group", Kind.REFERENCE, false, false, false, List.of(), List.of(), "groups",
                false);
        var plain = new Field("group", "Group", Kind.TEXT, false, true, false, List.of(), List.of(), null, false);
        when(catalog.fields(AREA, null)).thenReturn(List.of(readOnly, plain));

        assertThat(controller.options(AREA, "group", null, null, null, model, response)).isEqualTo(PROBLEM_FRAGMENT);

        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(model.getAttribute("message")).isEqualTo("The change is invalid.");
        verify(catalog, never()).choices(any(), any());
    }

    @Test
    void linkChoicesSignalFurtherPagesAndExplainFailures() {
        when(catalog.choices(eq(AREA), any())).thenReturn(new EditorialCatalog.Page(List.of(
                new EditorialCatalog.Summary("spells", MEMBER, "Fireball", "spells:fireball")), 25));

        assertThat(controller.linkChoices(AREA, "fire", model, response))
                .isEqualTo("admin/fragments/editorialLinkChoices");
        assertThat(model.getAttribute("links")).isEqualTo(new EditorialViews.Links(List.of(
                new EditorialViews.Option("spells:fireball", "Fireball", false)), true));

        doThrow(TITLE_REQUIRED).when(catalog).choices(eq(AREA), any());
        var invalidModel = new ExtendedModelMap();
        var invalid = new MockHttpServletResponse();
        assertThat(controller.linkChoices(AREA, "fire", invalidModel, invalid)).isEqualTo(PROBLEM_FRAGMENT);
        assertThat(invalid.getStatus()).isEqualTo(422);
        assertThat(invalidModel.getAttribute("message")).isEqualTo("The change is invalid.");

        doThrow(EditorialCatalogException.unavailable()).when(catalog).choices(eq(AREA), any());
        var unavailableModel = new ExtendedModelMap();
        var unavailable = new MockHttpServletResponse();
        assertThat(controller.linkChoices(AREA, "fire", unavailableModel, unavailable)).isEqualTo(PROBLEM_FRAGMENT);
        assertThat(unavailable.getStatus()).isEqualTo(503);
        assertThat(unavailableModel.getAttribute("message"))
                .isEqualTo("The search is unavailable. Reload the entry to continue editing.");
    }

    @Test
    void readOnlyMarkdownAndRelationshipsNeedNoMarkersOrSearches() {
        var text = new Field("text", "Text", Kind.MARKDOWN, false, false, false, List.of(), List.of(), null, false);
        var lists = new Field("lists", "Lists", Kind.REFERENCE, false, false, true, List.of(), List.of(),
                "spell-lists", true);
        when(catalog.fields(AREA, null)).thenReturn(List.of(text, lists));

        assertThat(controller.creation(AREA, model, request, response)).isEqualTo(EDIT);

        var page = (EditorialViews.EditPage) model.getAttribute("page");
        assertThat(page.inputs()).extracting(EditorialViews.Input::kind).containsExactly("readonly", "readonly");
        verify(catalog, never()).choices(any(), any());
    }

    @Test
    void aCreationFormOfAnUnknownCategoryIsNotFound() {
        when(catalog.fields(AREA, null)).thenThrow(EditorialCatalogException.notFound());

        assertThat(controller.creation(AREA, model, request, response)).isEqualTo(NOT_FOUND);

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isNull();
    }

    @Test
    void theLastSearchPageLinksNoFurtherPage() {
        when(catalog.search(AREA, null, 0, EditorialCatalog.DEFAULT_PAGE_SIZE)).thenReturn(
                new EditorialCatalog.Page(List.of(), null));

        controller.list(AREA, null, 0, model, request, response);

        var page = (EditorialViews.ListPage) model.getAttribute("page");
        assertThat(page.query()).isEmpty();
        assertThat(page.nextPath()).isNull();
    }

    @Test
    void anInvalidCreationKeepsTheDraftAndMarksTheControl() {
        when(catalog.fields(AREA, null)).thenReturn(List.of(TITLE));
        when(catalog.create(eq(AREA), any())).thenThrow(TITLE_REQUIRED);

        assertThat(controller.create(AREA, form("values.title", " "), model, request, response)).isEqualTo(EDIT);

        assertThat(response.getStatus()).isEqualTo(422);
        var page = (EditorialViews.EditPage) model.getAttribute("page");
        assertThat(page.messages()).containsExactly(new EditorialViews.Message("danger", "The change is invalid.",
                List.of("title: Title is required."), Map.of("title: Title is required.", "field-title")));
        assertThat(page.inputs().getFirst().problems()).containsExactly("Title is required.");
    }

    @Test
    void aNativeRecordPreviewKeepsThePostedRevision() {
        when(catalog.fields(AREA, ID)).thenReturn(List.of(TITLE));
        when(catalog.read(AREA, ID)).thenReturn(RECORD);
        when(previews.preview(eq(AREA), eq(ID), any(), any())).thenReturn(RENDERING);

        controller.preview(AREA, ID, form("revision", "5", "values.title", "Draft"), null, model, request, response);

        assertThat(((EditorialViews.EditPage) model.getAttribute("page")).revision()).isEqualTo("5");
    }

    @Test
    void aRecordSearchKeepsThePostedRevision() {
        when(catalog.fields(AREA, ID)).thenReturn(List.of(TITLE));
        when(catalog.read(AREA, ID)).thenReturn(RECORD);

        controller.search(AREA, ID, form("revision", "5", "values.title", "Draft"), model, request, response);

        assertThat(((EditorialViews.EditPage) model.getAttribute("page")).revision()).isEqualTo("5");
    }

    @Test
    void optionsPostTheReferenceKeyOrTheRelationshipUuid() {
        var publication = new Field("publication", "Publication", Kind.REFERENCE, true, true, false, List.of(),
                List.of(), "publications", false);
        var cosm = new Field("cosm", "Cosm", Kind.REFERENCE, false, true, false, List.of(), List.of(), "cosms", false);
        when(catalog.fields(AREA, null)).thenReturn(List.of(publication, cosm, LISTS));
        when(catalog.choices(eq(AREA), any())).thenReturn(new EditorialCatalog.Page(List.of(
                new EditorialCatalog.Summary("cosms", MEMBER, "Aysle", "aysle")), null));

        controller.options(AREA, "cosm", null, null, null, model, response);
        var cosms = (EditorialViews.Options) model.getAttribute("options");
        controller.options(AREA, "lists", null, null, null, model, response);
        var lists = (EditorialViews.Options) model.getAttribute("options");

        assertThat(cosms.options()).containsExactly(new EditorialViews.Option("aysle", "Aysle", false));
        assertThat(lists.options()).containsExactly(new EditorialViews.Option(MEMBER.toString(), "Aysle", false));
    }

    @Test
    void theLastLinkPageOffersNoMore() {
        controller.linkChoices(AREA, null, model, response);

        assertThat(model.getAttribute("links")).isEqualTo(new EditorialViews.Links(List.of(), false));
    }

    @Test
    void editableMarkdownOffersTheWritablePublicationsAndTheLinkCategories() {
        var text = new Field("text", "Text", Kind.MARKDOWN, false, true, false, List.of(), List.of(), null, false);
        when(catalog.fields(AREA, null)).thenReturn(List.of(text));
        when(catalog.choices(eq(AREA), any())).thenReturn(new EditorialCatalog.Page(List.of(
                new EditorialCatalog.Summary("publications", MEMBER, "Core Rules", "TORG-1")), null));

        controller.creation(AREA, model, request, response);

        var input = ((EditorialViews.EditPage) model.getAttribute("page")).inputs().getFirst();
        assertThat(input.kind()).isEqualTo("markdown");
        assertThat(input.markers()).containsExactly(new EditorialViews.Option("TORG-1", "Core Rules (TORG-1)", false));
        assertThat(input.links()).contains(new EditorialViews.Option(AREA, CatalogArea.SPELL.displayName(), true));
        verify(catalog).choices(AREA, new EditorialCatalog.ChoiceQuery(EditorialCatalog.Purpose.DRM_MARKER, null,
                null, null, 0, EditorialCatalog.MAX_PAGE_SIZE));
    }

    @Test
    void aSelectedRecordTheEditorMayNotReadIsNotOffered() {
        when(catalog.fields(AREA, null)).thenReturn(List.of(LISTS));
        when(catalog.read("spell-lists", SELECTED)).thenThrow(EditorialCatalogException.notFound());

        assertThat(controller.searchCreation(AREA, form("relationships.lists.present", "",
                "relationships.lists.selected", SELECTED.toString()), model, request, response)).isEqualTo(EDIT);

        var input = ((EditorialViews.EditPage) model.getAttribute("page")).inputs().getFirst();
        assertThat(input.options()).isEmpty();
    }

    private static MultiValueMap<String, String> form(String... pairs) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            form.add(pairs[i], pairs[i + 1]);
        }
        return form;
    }
}
