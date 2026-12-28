/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.image.ImageAccessDeniedException;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The framing that the shared image field sends with a form (ADR-042): stored for an upload or a kept stored image,
 * ignored without framing inputs, outside a request, for an external URL, and for an image of another user.
 */
class ImageFieldsFramingTest {
    private static final UUID UPLOADED = UUID.fromString("00000000-0000-4000-8000-0000000000b1");
    private static final UUID STORED = UUID.fromString("00000000-0000-4000-8000-0000000000b2");

    private final ImageCommand images = mock(ImageCommand.class);
    private final ImageFields fields = new ImageFields(images, TestLocalizer.create());
    private final OperativeCaller caller = new OperativeCaller("syn-handler", Set.of("HANDLER"));
    private final List<String> errors = new ArrayList<>();

    @AfterEach
    void resetRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static void request(final String... pairs) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        for (int i = 0; i < pairs.length; i += 2) {
            request.addParameter(pairs[i], pairs[i + 1]);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    void theFramingOfAnUploadIsStored() {
        when(images.upload(any(), any())).thenReturn(Image.builder().id(UPLOADED).build());
        request("imageFramingMode", "FOCAL_POINT", "imageFramingFocalX", "20", "imageFramingFocalY", "80");

        var image = fields.resolve("image", null, null, new MockMultipartFile("imageFile", "a.png", "image/png",
                new byte[]{1}), false, caller, errors);

        assertThat(image.uploaded()).isEqualTo(UPLOADED);
        verify(images).frame(eq(UPLOADED), eq(ImageFraming.of(ImageFramingMode.FOCAL_POINT, 0.2, 0.8, null, null,
                null, null)), any());
    }

    @Test
    void theFramingOfAKeptStoredImageIsStoredAndAForeignImageIsIgnored() {
        request("portraitFramingMode", "FRAME", "portraitFramingCropX", "10", "portraitFramingCropY", "10",
                "portraitFramingCropWidth", "50", "portraitFramingCropHeight", "50");

        fields.resolve("portrait", "/images/" + STORED, "/images/" + STORED, null, false, caller, errors);
        verify(images).frame(eq(STORED), any(), any());

        doThrow(new ImageAccessDeniedException("foreign")).when(images).frame(eq(STORED), any(), any());
        assertThat(fields.resolve("portrait", "/images/" + STORED, "/images/" + STORED, null, false, caller, errors).url())
                .isEqualTo("/images/" + STORED);
        assertThat(errors).isEmpty();
    }

    @Test
    void withoutFramingInputsAnExternalUrlOrARequestNothingIsFramed() {
        request();
        fields.resolve("image", "/images/" + STORED, "/images/" + STORED, null, false, caller, errors);

        request("imageFramingMode", "FOCAL_POINT");
        String external = "https://example.org/a.png";
        fields.resolve("image", external, external, null, false, caller, errors);
        fields.resolve("image", "/images/" + STORED, null, null, false, caller, errors);
        fields.resolve("image", "/images/" + STORED, "/images/" + STORED, null, true, caller, errors);

        RequestContextHolder.resetRequestAttributes();
        fields.resolve("image", "/images/" + STORED, "/images/" + STORED, null, false, caller, errors);

        verify(images, never()).frame(any(), any(), any());
    }

    @Test
    void anotherStoredImageWhoseAddressTheUserTypedKeepsItsFraming() {
        request("imageFramingMode", "FOCAL_POINT", "imageFramingFocalX", "20", "imageFramingFocalY", "80");

        for (String before : new String[] {null, "/images/" + UPLOADED, "https://example.org/a.png"}) {
            assertThat(fields.resolve("image", before, "/images/" + STORED, null, false, caller, errors).url())
                    .isEqualTo("/images/" + STORED);
        }

        verify(images, never()).frame(any(), any(), any());
    }
}
