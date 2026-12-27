/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image;

import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * The framing of an image over REST against its authoritative OpenAPI contract (ADR-006, ADR-008, ADR-042).
 */
@ExtendWith(MockitoExtension.class)
class ImageFramingEndpointTest {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "image-framing-api.openapi.yaml").toAbsolutePath().normalize();
    private static OpenApiContract contract;

    @Mock
    private ImageCommand command;
    @Mock
    private ImageQuery query;
    private MockMvc mvc;
    private final UUID id = UUID.fromString("00000000-0000-4000-8000-0000000f0001");

    @BeforeAll
    static void loadContract() {
        contract = OpenApiContract.load(SPECIFICATION);
        assertThat(contract.problems()).isEmpty();
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ImageController(command, query, new TorgImagesProperties())).build();
    }

    private MockHttpServletResponse call(final String accept, final int status) throws Exception {
        var path = "/images/" + id + "/framing";
        var response = mvc.perform(get(path).accept(accept)).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(status);
        var builder = ContractResponse.status(response.getStatus());
        if (response.getContentType() != null) {
            builder.contentType(response.getContentType());
        }
        if (!response.getContentAsString().isEmpty()) {
            builder.body(response.getContentAsString());
        }
        assertThat(contract.validateResponse(path, "GET", builder.build())).isEmpty();
        return response;
    }

    @Test
    void anImageWithoutFramingAnswersWithTheCentreAndItsSize() throws Exception {
        when(query.findById(id)).thenReturn(Optional.of(Image.builder().id(id).width(1600).height(900).build()));

        var response = call(ImageController.FRAMING_MEDIA_TYPE, 200);

        assertThat(response.getContentAsString()).contains("\"mode\":\"FOCAL_POINT\"", "\"focalX\":0.5",
                "\"width\":1600", "\"height\":900").doesNotContain("cropX");
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-cache");
        assertThat(response.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    }

    @Test
    void aFrameIsDeliveredWithoutAnUnknownSize() throws Exception {
        var framing = ImageFraming.of(ImageFramingMode.FRAME, 0.3, 0.4, 0.1, 0.2, 0.5, 0.6);
        when(query.findById(id)).thenReturn(Optional.of(Image.builder().id(id).width(10).framing(framing).build()));

        var response = call("application/json", 200);

        assertThat(response.getContentAsString()).contains("\"mode\":\"FRAME\"", "\"cropX\":0.1", "\"cropHeight\":0.6")
                .doesNotContain("width");
    }

    @Test
    void aSizeWithoutWidthIsLeftOut() throws Exception {
        when(query.findById(id)).thenReturn(Optional.of(Image.builder().id(id).height(10).build()));

        assertThat(call("application/json", 200).getContentAsString()).doesNotContain("height");
    }

    @Test
    void anUnknownImageIsNotFound() throws Exception {
        when(query.findById(id)).thenReturn(Optional.empty());

        call("application/json", 404);
    }
}
