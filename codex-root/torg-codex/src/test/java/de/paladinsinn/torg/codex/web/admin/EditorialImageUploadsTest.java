/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Field;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog.Kind;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.InvalidImageException;
import de.paladinsinn.torg.core.content.image.ImageCallerResolver;
import de.paladinsinn.torg.core.domain.image.Image;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The images of the form of a record (ADR-025, ADR-042): the chosen files are stored, the removal marks are read, and a
 * refused change deletes the new images again.
 */
class EditorialImageUploadsTest {
    private static final UUID FIRST = new UUID(1, 3);
    private static final UUID SECOND = new UUID(1, 5);
    private static final ImageCaller CALLER = new ImageCaller(new UUID(1, 4).toString(), false);
    private static final Field NAME = new Field("name", "Name", Kind.TEXT, true, true, false, List.of(), List.of(),
            null, false);
    private static final Field LOGO = new Field("logo", "Logo", Kind.IMAGE, false, true, false, List.of(), List.of(),
            null, false);
    private static final Field ICON = new Field("icon", "Icon", Kind.IMAGE, false, true, false, List.of(), List.of(),
            null, false);

    private final ImageCommand images = mock(ImageCommand.class);
    private final ImageCallerResolver callers = mock(ImageCallerResolver.class);
    private final Authentication editor = new TestingAuthenticationToken("editor", "x");
    private EditorialImageUploads uploads;

    @BeforeEach
    void setUp() {
        uploads = new EditorialImageUploads(images, callers);
        when(callers.resolve(editor, false)).thenReturn(CALLER);
        when(images.upload(any(), eq(CALLER))).thenReturn(Image.builder().id(FIRST).build())
                .thenReturn(Image.builder().id(SECOND).build());
    }

    private static MultiValueMap<String, String> removed(final String... fields) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        for (String field : fields) {
            form.add(field + "Remove", "true");
        }
        return form;
    }

    private static Map<String, MultipartFile> file(final String name) {
        return Map.of(name, new MockMultipartFile(name, new byte[] {1}));
    }

    @Test
    void anUploadAndARemovalAreValuesOfTheChange() {
        var result = uploads.collect(editor, List.of(NAME, LOGO, ICON), file("iconFile"), removed("logo"));

        Map<String, Object> expected = new HashMap<>(Collections.singletonMap("logo", null));
        expected.put("icon", "/images/" + FIRST);
        assertThat(result.values()).isEqualTo(expected);
        assertThat(result.stored()).containsExactly(FIRST);
        verify(images, never()).delete(any(), any());
    }

    @Test
    void aFormWithoutAFileOrAMarkChangesNothingAndNeedsNoCaller() {
        var result = uploads.collect(null, List.of(NAME, LOGO),
                Map.of("logoFile", new MockMultipartFile("logoFile", new byte[0])), removed());

        assertThat(result.values()).isEmpty();
        assertThat(result.stored()).isEmpty();
        verifyNoInteractions(images, callers);
    }

    @Test
    void aFileOfAFieldThatIsNoImageIsIgnored() {
        var result = uploads.collect(editor, List.of(NAME), file("nameFile"), removed("name"));

        assertThat(result.values()).isEmpty();
        verifyNoInteractions(images);
    }

    @Test
    void theCallerIsResolvedOnceForSeveralFiles() {
        Map<String, MultipartFile> files = Map.of("logoFile", new MockMultipartFile("logoFile", new byte[] {1}),
                "iconFile", new MockMultipartFile("iconFile", new byte[] {2}));

        var result = uploads.collect(editor, List.of(LOGO, ICON), files, removed());

        assertThat(result.stored()).hasSize(2);
        verify(callers).resolve(editor, false);
    }

    @Test
    void anInvalidFileIsReportedAtItsFieldAndTheImagesBeforeItAreDeleted() {
        when(images.upload(any(), eq(CALLER))).thenReturn(Image.builder().id(FIRST).build())
                .thenThrow(new InvalidImageException(List.of("Too large.", "No image.")));
        Map<String, MultipartFile> files = Map.of("logoFile", new MockMultipartFile("logoFile", new byte[] {1}),
                "iconFile", new MockMultipartFile("iconFile", new byte[] {2}));

        assertThatThrownBy(() -> uploads.collect(editor, List.of(LOGO, ICON), files, removed()))
                .isInstanceOfSatisfying(EditorialCatalogException.class, failure ->
                        assertThat(failure.issues()).singleElement()
                                .returns("icon", issue -> issue.field())
                                .returns("Too large. No image.", issue -> issue.message()));

        verify(images).delete(FIRST, CALLER);
    }

    @Test
    void anUnreadableFileIsReportedAtItsField() throws IOException {
        MultipartFile unreadable = mock(MultipartFile.class);
        when(unreadable.isEmpty()).thenReturn(false);
        when(unreadable.getBytes()).thenThrow(new IOException("gone"));

        assertThatThrownBy(() -> uploads.collect(editor, List.of(LOGO), Map.of("logoFile", unreadable), removed()))
                .isInstanceOfSatisfying(EditorialCatalogException.class, failure ->
                        assertThat(failure.issues().getFirst().message()).startsWith("The file could not be read."));

        verify(images, never()).delete(any(), any());
    }

    @Test
    void discardingDeletesTheNewImagesOfTheCaller() {
        var result = uploads.collect(editor, List.of(LOGO, ICON), Map.of("logoFile",
                new MockMultipartFile("logoFile", new byte[] {1}), "iconFile",
                new MockMultipartFile("iconFile", new byte[] {2})), removed());

        uploads.discard(result);

        verify(images).delete(FIRST, CALLER);
        verify(images).delete(SECOND, CALLER);
    }

    @Test
    void discardingNothingTouchesNoImage() {
        uploads.discard(EditorialImageUploads.Uploads.NONE);

        verifyNoInteractions(images);
    }

    @Test
    void theViewOfAnImageFieldHasNoFramingAndNoUrlImport() {
        var view = EditorialImageUploads.view(LOGO, "/images/" + FIRST);

        assertThat(view.id()).isEqualTo("image-logo");
        assertThat(view.fileName()).isEqualTo("logoFile");
        assertThat(view.removeName()).isEqualTo("logoRemove");
        assertThat(view.src()).isEqualTo("/images/" + FIRST);
        assertThat(view.removable()).isTrue();
        assertThat(view.hasUrl()).isFalse();
        assertThat(view.framingName()).isNull();
        assertThat(EditorialImageUploads.view(LOGO, "").src()).isNull();
        assertThat(EditorialImageUploads.view(LOGO, "").removable()).isFalse();
        assertThat(EditorialImageUploads.view(LOGO, null).src()).isNull();
    }
}
