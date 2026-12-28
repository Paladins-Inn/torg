/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The owner of the images of the forms (ADR-042): the user profile of the caller. A caller without a profile frames and
 * discards only the image that it uploaded in the same request. All data is synthetic.
 */
class ImageFieldsOwnerTest {
    private static final UUID UPLOADED = UUID.fromString("00000000-0000-4000-8000-0000000000b3");
    private static final UUID STORED = UUID.fromString("00000000-0000-4000-8000-0000000000b4");
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000b5");
    private static final MockMultipartFile FILE = new MockMultipartFile("imageFile", "a.png", "image/png",
            new byte[]{1});

    private final ImageCommand images = mock(ImageCommand.class);
    private final ImageFields fields = new ImageFields(images, TestLocalizer.create());

    @AfterEach
    void resetRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    private void uploadFrameAndDiscard(final OperativeCaller caller) {
        when(images.upload(any(), any())).thenReturn(Image.builder().id(UPLOADED).build());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addParameter("imageFramingMode", "FOCAL_POINT");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        fields.discard(fields.resolve("image", null, null, FILE, false, caller, new ArrayList<>()), caller);
        fields.resolve("image", "/images/" + STORED, "/images/" + STORED, null, false, caller, new ArrayList<>());
    }

    @Test
    void theUserProfileOwnsTheUpload() {
        uploadFrameAndDiscard(new OperativeCaller("syn-handler", Set.of("HANDLER"), PROFILE));

        ImageCaller owner = new ImageCaller(PROFILE.toString(), "syn-handler", false);
        verify(images).upload(any(), eq(owner));
        verify(images).frame(eq(UPLOADED), any(), eq(owner));
        verify(images).delete(UPLOADED, owner);
        verify(images).frame(eq(STORED), any(), eq(owner));
    }

    @Test
    void aCallerWithoutAProfileHandlesOnlyTheUploadOfTheRequest() {
        uploadFrameAndDiscard(new OperativeCaller("syn-handler", Set.of("HANDLER")));

        ImageCaller nobody = new ImageCaller(null, "syn-handler", false);
        verify(images).upload(any(), eq(nobody));
        verify(images).frame(eq(UPLOADED), any(), eq(new ImageCaller(null, true)));
        verify(images).delete(UPLOADED, new ImageCaller(null, true));
        verify(images).frame(eq(STORED), any(), eq(nobody));
    }
}
