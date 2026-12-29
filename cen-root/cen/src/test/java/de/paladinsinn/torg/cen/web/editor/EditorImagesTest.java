/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.domain.event.ArticleChanged;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.image.RemoteImageImport;
import de.paladinsinn.torg.core.application.image.RemoteImageImportException;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockMultipartHttpServletRequest;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The images of the editing page: a new image by file or address, its refusals, and the changed framings (ADR-042). */
class EditorImagesTest {
    private static final UUID ID = new UUID(0, 1);
    private static final UUID ARTICLE = new UUID(0, 2);
    private static final String URL = "https://example.org/a.png";
    private static final ImageFraming STORED = ImageFraming.of(ImageFramingMode.FRAME, 0.3333, 0.5, 0.1, 0.2, 0.3, 0.4);

    private final ImageCommand command = mock(ImageCommand.class);
    private final List<ArticleChanged> events = new ArrayList<>();

    private EditorImages images(final ImageFraming stored, final RemoteImageImport remote) {
        ImageQuery query = id -> Optional.of(Image.builder().id(id).framing(stored).build());
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        if (remote != null) {
            beans.addBean("remote", remote);
        }
        return new EditorImages(command, query, beans.getBeanProvider(RemoteImageImport.class),
                events::add);
    }

    private static EditorImages.NewImage url(final ImageFraming framing) {
        return new EditorImages.NewImage(null, URL, framing);
    }

    @Test
    void aNewImageIsReadFromTheFileOrTheAddress() {
        MockMultipartHttpServletRequest multipart = new MockMultipartHttpServletRequest();
        multipart.addFile(new MockMultipartFile("newImageFile", new byte[] {1}));
        multipart.addParameter("newImageFramingMode", "FOCAL_POINT");
        MockMultipartHttpServletRequest empty = new MockMultipartHttpServletRequest();
        empty.addFile(new MockMultipartFile("newImageFile", new byte[0]));
        MockHttpServletRequest plain = new MockHttpServletRequest();
        plain.addParameter("newImageUrl", " " + URL + " ");

        assertThat(EditorImages.read(multipart).file()).isNotNull();
        assertThat(EditorImages.read(multipart).framing()).isEqualTo(ImageFraming.CENTRE);
        assertThat(EditorImages.read(multipart).isPresent()).isTrue();
        assertThat(EditorImages.read(empty).isPresent()).isFalse();
        assertThat(EditorImages.read(plain)).isEqualTo(url(null));
        assertThat(EditorImages.read(plain).isPresent()).isTrue();
    }

    @Test
    void anImageOfAnotherWebsiteIsDownloadedOnceAndFramed() {
        when(command.upload(any(), any())).thenReturn(Image.builder().id(ID).build());
        EditorImages images = images(null, address -> address.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        assertThat(images.urlImport()).isTrue();
        assertThat(images.store(url(STORED), "syn")).isEqualTo(ID);

        verify(command).frame(ID, STORED, new ImageCaller("syn", false));
    }

    @Test
    void anEditorWithoutAProfileFramesTheOwnUpload() {
        when(command.upload(any(), any())).thenReturn(Image.builder().id(ID).build());

        images(null, address -> new byte[] {1}).store(url(STORED), null);

        verify(command).upload(new byte[] {1}, new ImageCaller(null, false));
        verify(command).frame(ID, STORED, new ImageCaller(null, true));
    }

    @ParameterizedTest
    @CsvSource({"FORBIDDEN, editor.error.image-url-forbidden", "FAILED, editor.error.image-url-failed",
        "TOO_LARGE, editor.error.image-invalid"})
    void aRefusedAddressNamesTheReason(final RemoteImageImportException.Reason reason, final String key) {
        EditorImages images = images(null, address -> {
            throw new RemoteImageImportException(reason, "SYN");
        });

        assertThatThrownBy(() -> images.store(url(null), "syn")).isInstanceOf(ImageInputException.class)
                .extracting("field", "key").containsExactly(FieldError.NEW_IMAGE_URL, key);
    }

    @Test
    void withoutTheImportAnAddressIsNoImageAndAnUnreadableFileIsInvalid() {
        EditorImages images = images(null, null);
        EditorImages.NewImage unreadable = new EditorImages.NewImage(new MockMultipartFile("f", new byte[] {1}) {
            @Override
            public byte[] getBytes() throws IOException {
                throw new IOException("SYN");
            }
        }, "", null);

        assertThat(images.urlImport()).isFalse();
        assertThatThrownBy(() -> images.store(url(null), "syn")).isInstanceOf(ImageInputException.class)
                .extracting("key").isEqualTo("editor.error.image-missing");
        assertThatThrownBy(() -> images.store(unreadable, "syn")).isInstanceOf(ImageInputException.class)
                .extracting("field", "key").containsExactly(FieldError.NEW_IMAGE_FILE, "editor.error.image-invalid");
    }

    static Stream<ImageFraming> changedFramings() {
        return Stream.of(
                new ImageFraming(ImageFramingMode.FOCAL_POINT, 0.333, 0.5, 0.1, 0.2, 0.3, 0.4),
                new ImageFraming(ImageFramingMode.FRAME, 0.4, 0.5, 0.1, 0.2, 0.3, 0.4),
                new ImageFraming(ImageFramingMode.FRAME, 0.333, 0.6, 0.1, 0.2, 0.3, 0.4),
                new ImageFraming(ImageFramingMode.FRAME, 0.333, 0.5, 0.2, 0.2, 0.3, 0.4),
                new ImageFraming(ImageFramingMode.FRAME, 0.333, 0.5, 0.1, 0.3, 0.3, 0.4),
                new ImageFraming(ImageFramingMode.FRAME, 0.333, 0.5, 0.1, 0.2, 0.4, 0.4),
                new ImageFraming(ImageFramingMode.FRAME, 0.333, 0.5, 0.1, 0.2, 0.3, 0.5),
                new ImageFraming(ImageFramingMode.FRAME, 0.333, 0.5, null, null, null, null));
    }

    @ParameterizedTest
    @MethodSource("changedFramings")
    void aChangedFramingIsStoredByAnyEditorOfTheArticle(final ImageFraming framing) {
        EditorImages images = images(STORED, null);

        assertThat(images.anyChanged(Map.of(ID, framing))).isTrue();
        images.frame(ARTICLE, Map.of(ID, framing), "syn");

        verify(command).frame(ID, framing, new ImageCaller("syn", true));
        assertThat(events).containsExactly(new ArticleChanged(ARTICLE, ArticleChanged.Change.SAVED));
    }

    @Test
    void theRoundingOfTheFormIsNoChange() {
        ImageFraming rounded = ImageFraming.of(ImageFramingMode.FRAME, 0.333, 0.5, 0.1, 0.2, 0.3, 0.4);
        EditorImages images = images(STORED, null);

        images.frame(ARTICLE, Map.of(ID, rounded), "syn");

        assertThat(images.anyChanged(Map.of(ID, rounded))).isFalse();
        assertThat(images(null, null).anyChanged(Map.of(ID, ImageFraming.CENTRE))).isFalse();
        assertThat(images.anyChanged(Map.of())).isFalse();
        verify(command, never()).frame(any(), any(), any());
        assertThat(events).isEmpty();
        assertThat(List.of(images.framing(ID), images(null, null).framing(ID)))
                .containsExactly(STORED, ImageFraming.CENTRE);
    }

    /** The articles are gone, so a failure for one image must not keep the others. */
    @Test
    void aFailureForOneImageOfADeletedArticleDoesNotStopTheOthers() {
        UUID broken = new UUID(0, 3);
        doThrow(new IllegalStateException("SYN")).when(command).delete(broken, new ImageCaller("syn", true));

        images(null, null).deleteAll(List.of(broken, ID), "syn");

        verify(command).delete(broken, new ImageCaller("syn", true));
        verify(command).delete(ID, new ImageCaller("syn", true));
    }
}
