/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Change;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.InvalidImageException;
import de.paladinsinn.torg.core.domain.image.Image;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.View;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** The pages of single actions on a record: the images of a faction and the deletion (ADR-025, ADR-042). */
class EditorialActionControllersTest {
    private static final String AREA = "factions";
    private static final UUID ID = new UUID(1, 1);
    private static final UUID STORED = new UUID(1, 2);
    private static final UUID UPLOADED = new UUID(1, 3);
    private static final ImageCaller CALLER = new ImageCaller(new UUID(1, 4).toString(), false);
    private static final Field LOGO = new Field("logo", "Logo", Kind.IMAGE, false, true, false, List.of(), List.of(),
            null, false);
    private static final Field ICON = new Field("icon", "Icon", Kind.IMAGE, false, true, false, List.of(), List.of(),
            null, false);
    private static final Field NAME = new Field("name", "Name", Kind.TEXT, true, true, false, List.of(), List.of(),
            null, false);
    private static final EditorialCatalogException STALE = EditorialCatalogException.stale();

    private final EditorialCatalog catalog = mock(EditorialCatalog.class);
    private final ImageCommand images = mock(ImageCommand.class);
    private final Authentication editor = new TestingAuthenticationToken("editor", "x");
    private final ExtendedModelMap model = new ExtendedModelMap();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private EditorialImageController imagePages;
    private EditorialDeletionController deletion;

    @BeforeEach
    void setUp() {
        EditorialChrome chromes = mock(EditorialChrome.class);
        when(chromes.of(anyString(), any(HttpServletRequest.class))).thenAnswer(call ->
                new EditorialViews.Chrome(call.getArgument(0), null, null, null));
        when(chromes.of(anyString(), any(), any(HttpServletRequest.class))).thenAnswer(call ->
                new EditorialViews.Chrome(call.getArgument(0), null, null, null));
        var pages = new EditorialActionPages(chromes);
        imagePages = new EditorialImageController(catalog, pages, images, (authentication, privileged) -> CALLER);
        deletion = new EditorialDeletionController(catalog, pages);
        Map<String, Object> values = new HashMap<>(Map.of("logo", "/images/" + STORED));
        values.put("icon", null);
        when(catalog.read(AREA, ID)).thenReturn(new EditorialCatalog.Record(
                new EditorialCatalog.Summary(AREA, ID, "Syn"), 7, values));
        when(catalog.fields(AREA, ID)).thenReturn(List.of(NAME, LOGO, ICON));
        when(images.upload(any(), eq(CALLER))).thenReturn(Image.builder().id(UPLOADED).build());
    }

    private String save(final Map<String, MultipartFile> files, final String... removed) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        for (String field : removed) {
            form.add(field + "Remove", "true");
        }
        return imagePages.save(AREA, ID, 7, files, form, editor, model, request, response);
    }

    private static Map<String, MultipartFile> file(final String name) {
        return Map.of(name, new MockMultipartFile(name, new byte[] {1}));
    }

    private EditorialViews.ImagesPage imagesPage() {
        return (EditorialViews.ImagesPage) model.getAttribute("page");
    }

    @Test
    void thePageOfTheImagesShowsAnUploadFieldForEachImage() {
        assertThat(imagePages.show(AREA, ID, model, request, response)).isEqualTo("admin/pages/catalogImages");

        var page = imagesPage();
        assertThat(page.recordPath()).isEqualTo("/admin/catalog/factions/" + ID);
        assertThat(page.areaLabel()).isEqualTo("Factions");
        assertThat(page.revision()).isEqualTo(7);
        assertThat(page.message()).isNull();
        assertThat(page.images()).extracting(EditorialViews.ImageInput::label).containsExactly("Logo", "Icon");
        assertThat(page.images().getFirst().view()).returns("/images/" + STORED, view -> view.src())
                .returns("logoFile", view -> view.fileName()).returns("Logo of Syn", view -> view.alt())
                .returns(true, view -> view.removable()).returns(null, view -> view.error());
        assertThat(page.images().getLast().view().removable()).isFalse();
    }

    @Test
    void anUploadAndARemovalBecomeOneChangeOfTheRecord() {
        assertThat(save(file("iconFile"), "logo")).isEqualTo("redirect:/admin/catalog/factions/" + ID);

        Map<String, Object> values = new HashMap<>(Collections.singletonMap("logo", null));
        values.put("icon", "/images/" + UPLOADED);
        verify(catalog).update(AREA, ID, 7, new Change(values, null));
        verify(images, never()).delete(any(), any());
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
    }

    @Test
    void aFormWithoutAFileChangesNothing() {
        assertThat(save(Map.of("logoFile", new MockMultipartFile("logoFile", new byte[0]))))
                .startsWith("redirect:");

        verify(catalog, never()).update(any(), any(), anyLong(), any());
        verifyNoInteractions(images);
    }

    @Test
    void aRefusedChangeDeletesTheUploadedImagesAndNamesTheReasonAtTheField() {
        when(catalog.update(any(), any(), anyLong(), any())).thenThrow(EditorialCatalogException.invalid(List.of(
                new EditorialCatalog.Issue("icon", "square-png", "Too wide."))));

        assertThat(save(file("iconFile"))).isEqualTo("admin/pages/catalogImages");

        verify(images).delete(UPLOADED, CALLER);
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(imagesPage().message()).isEqualTo("The change is invalid.");
        assertThat(imagesPage().chrome().title()).startsWith("Error: ");
        assertThat(imagesPage().images().getLast().view().error()).isEqualTo("Too wide.");
        assertThat(imagesPage().images().getFirst().view().error()).isNull();
    }

    @Test
    void anInvalidOrUnreadableFileIsReportedAtItsField() throws IOException {
        when(images.upload(any(), any())).thenThrow(new InvalidImageException(List.of("Too large.", "No image.")));
        save(file("logoFile"));
        assertThat(imagesPage().images().getFirst().view().error()).isEqualTo("Too large. No image.");

        MultipartFile unreadable = mock(MultipartFile.class);
        when(unreadable.getBytes()).thenThrow(new IOException("gone"));
        save(Map.of("logoFile", unreadable));
        assertThat(imagesPage().images().getFirst().view().error()).startsWith("The file could not be read.");
        verify(catalog, never()).update(any(), any(), anyLong(), any());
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
        when(catalog.update(any(), any(), anyLong(), any())).thenThrow(failure);
        assertThat(save(file("logoFile"))).isEqualTo(view);
        assertThat(response.getStatus()).isEqualTo(status);

        doThrow(failure).when(catalog).delete(AREA, ID, 7);
        assertThat(deletion.delete(AREA, ID, 7, model, request, response)).isEqualTo(view);

        when(catalog.read(AREA, ID)).thenThrow(failure);
        assertThat(imagePages.show(AREA, ID, model, request, response)).isEqualTo(view);
        assertThat(deletion.confirm(AREA, ID, model, request, response)).isEqualTo(view);
    }

    @Test
    void aCategoryWithoutImagesHasNoPageForThem() {
        when(catalog.fields(AREA, ID)).thenReturn(List.of(NAME));

        assertThat(imagePages.show(AREA, ID, model, request, response)).isEqualTo("admin/pages/catalogNotFound");
        assertThat(save(file("logoFile"))).isEqualTo("admin/pages/catalogNotFound");
        verifyNoInteractions(images);
    }

    @Test
    void aDeletionNeedsAConfirmationAndLeadsToTheList() {
        assertThat(deletion.confirm(AREA, ID, model, request, response)).isEqualTo("admin/pages/catalogDelete");
        var page = (EditorialViews.DeletePage) model.getAttribute("page");
        assertThat(page).returns("Syn", EditorialViews.DeletePage::name).returns(7L, EditorialViews.DeletePage::revision)
                .returns("/admin/catalog/factions/" + ID, EditorialViews.DeletePage::recordPath)
                .returns(null, EditorialViews.DeletePage::message);

        assertThat(deletion.delete(AREA, ID, 7, model, request, response)).isEqualTo("redirect:/admin/catalog/factions");
        verify(catalog).delete(AREA, ID, 7);
        assertThat(request.getAttribute(View.RESPONSE_STATUS_ATTRIBUTE)).isEqualTo(HttpStatus.SEE_OTHER);
    }

    @Test
    void aStaleDeletionAsksAgain() {
        doThrow(STALE).when(catalog).delete(AREA, ID, 6);

        assertThat(deletion.delete(AREA, ID, 6, model, request, response)).isEqualTo("admin/pages/catalogDelete");

        assertThat(response.getStatus()).isEqualTo(412);
        assertThat(((EditorialViews.DeletePage) model.getAttribute("page")).message()).isEqualTo(STALE.getMessage());
        assertThat(EditorialActionPages.label("nowhere")).isEqualTo("nowhere");
    }

    @Test
    void theEditorOnlyShowsTheImagesAndLinksTheirPageAndTheDeletion() {
        Map<String, Object> saved = Map.of("logo", "/images/" + STORED);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>(Map.of("values.logo", List.of("/images/other")));
        var inputs = EditorialForms.inputs(List.of(LOGO, ICON), saved, form, Map.of(), Map.of(),
                (area, value) -> java.util.Optional.empty(), EditorialViews.Authoring.NONE);

        assertThat(inputs).extracting(EditorialViews.Input::kind).containsOnly("image");
        assertThat(inputs).extracting(EditorialViews.Input::value).containsExactly("/images/" + STORED, "");
        assertThat(EditorialForms.change(form, List.of(LOGO)).values()).isEmpty();
        assertThat(EditorialForms.controls(List.of(LOGO, NAME))).hasSize(1);

        assertThat(edit(ID, AREA, inputs)).returns("/admin/catalog/factions/" + ID + "/images",
                EditorialViews.EditPage::imagesPath).returns("/admin/catalog/factions/" + ID + "/delete",
                EditorialViews.EditPage::deletePath);
        assertThat(edit(null, AREA, inputs)).returns(null, EditorialViews.EditPage::imagesPath)
                .returns(null, EditorialViews.EditPage::deletePath);
        assertThat(edit(ID, "spells", List.of())).returns(null, EditorialViews.EditPage::imagesPath)
                .returns(null, EditorialViews.EditPage::deletePath);
        var issue = new EditorialCatalog.Issue("logo", "unknown-image", "Gone.");
        assertThat(EditorialForms.mark(edit(ID, AREA, inputs), List.of(issue)).inputs())
                .noneMatch(EditorialViews.Input::invalid);
    }

    private static EditorialViews.EditPage edit(final UUID id, final String area, final List<EditorialViews.Input> inputs) {
        return new EditorialViews.EditPage(null, area, "Area", id, "Syn", "7", inputs, List.of(), false, null);
    }
}
