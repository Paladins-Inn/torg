/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.InvalidImageException;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The image field of the forms: an external URL, an upload, or the removal, and the clean-up of a rejected form.
 */
class ImageFieldsTest {
    private static final UUID IMAGE = UUID.fromString("00000000-0000-4000-8000-0000000000a1");

    private final ImageCommand images = mock(ImageCommand.class);
    private final MessageLocalizer t = TestLocalizer.create();
    private final ImageFields fields = new ImageFields(images, t);
    private final OperativeCaller caller = new OperativeCaller("syn-handler", Set.of("HANDLER"));
    private final List<String> errors = new ArrayList<>();

    @Test
    void aUrlWithoutUploadIsKeptAndABlankOneMeansNoImage() {
        assertThat(fields.resolve("https://example.org/a.png", null, false, caller, errors))
                .isEqualTo(new ImageFields.Image("https://example.org/a.png", null));
        assertThat(fields.resolve(" ", new MockMultipartFile("imageFile", new byte[0]), false, caller, errors))
                .isEqualTo(new ImageFields.Image(null, null));
        assertThat(errors).isEmpty();
        verifyNoInteractions(images);
    }

    @Test
    void anUploadReplacesTheUrlAndIsDeletedWhenTheFormIsRejected() {
        when(images.upload(any(), any(ImageCaller.class))).thenReturn(Image.builder().id(IMAGE).build());

        ImageFields.Image image = fields.resolve("https://example.org/ignored.png",
                new MockMultipartFile("imageFile", "a.png", "image/png", new byte[]{1, 2}), false, caller, errors);
        fields.discard(image, caller);

        assertThat(image).isEqualTo(new ImageFields.Image("/images/" + IMAGE, IMAGE));
        assertThat(errors).isEmpty();
        verify(images).delete(any(), any(ImageCaller.class));
    }

    @Test
    void anInvalidOrUnreadableUploadAddsAnErrorAndKeepsTheUrl() throws IOException {
        when(images.upload(any(), any(ImageCaller.class))).thenThrow(new InvalidImageException(List.of("type")));
        MultipartFile unreadable = mock(MultipartFile.class);
        when(unreadable.isEmpty()).thenReturn(false);
        when(unreadable.getBytes()).thenThrow(new IOException("broken"));

        ImageFields.Image invalid = fields.resolve("https://example.org/a.png",
                new MockMultipartFile("imageFile", "a.png", "image/png", new byte[]{1}), false, caller, errors);
        ImageFields.Image broken = fields.resolve(null, unreadable, false, caller, errors);

        assertThat(invalid).isEqualTo(new ImageFields.Image("https://example.org/a.png", null));
        assertThat(broken).isEqualTo(new ImageFields.Image(null, null));
        assertThat(errors).containsExactly(t.text("error.image-invalid"), t.text("error.image-invalid"));
    }

    @Test
    void theRemovalIgnoresUrlAndUploadAndAnImageWithoutUploadIsNotDeleted() {
        ImageFields.Image removed = fields.resolve("https://example.org/a.png",
                new MockMultipartFile("imageFile", "a.png", "image/png", new byte[]{1}), true, caller, errors);
        fields.discard(removed, caller);

        assertThat(removed).isEqualTo(new ImageFields.Image(null, null));
        verify(images, never()).upload(any(), any());
        verify(images, never()).delete(any(), any());
    }
}
