/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.image.InvalidImageException;
import de.paladinsinn.torg.core.domain.image.Image;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ImageControllerTest {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1};

    @Mock
    private ImageCommand command;
    @Mock
    private ImageQuery query;
    private MockMvc mvc;
    private final UUID id = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ImageController(command, query, new TorgImagesProperties()))
                .build();
    }

    private Authentication user(String... roles) {
        return new TestingAuthenticationToken("jane", "n/a", roles);
    }

    private MockMultipartFile file() {
        return new MockMultipartFile("file", "p.png", "image/png", PNG);
    }

    @Test
    void servesStoredImagesWithSafeCachingHeaders() throws Exception {
        when(query.findById(id)).thenReturn(Optional.of(Image.builder().id(id).contentType("image/png").data(PNG).build()));

        mvc.perform(get("/images/" + id))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", "max-age=31536000, public, immutable"))
                .andExpect(content().bytes(PNG));
    }

    @Test
    void unknownImagesAre404() throws Exception {
        when(query.findById(id)).thenReturn(Optional.empty());

        mvc.perform(get("/images/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void uploadCreatesTheImageForTheCaller() throws Exception {
        var created = Image.builder().id(id).build();
        when(command.upload(any(), any())).thenReturn(created);

        mvc.perform(multipart("/ctx/api/images").file(file()).principal(user("ROLE_PLAYER")).contextPath("/ctx"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/ctx/images/" + id))
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.url").value("/images/" + id));

        var caller = ArgumentCaptor.forClass(ImageCaller.class);
        verify(command).upload(any(), caller.capture());
        assertThat(caller.getValue()).isEqualTo(new ImageCaller("jane", false));
    }

    @Test
    void theApplicationNamesTheCallerWithItsOwnResolver() throws Exception {
        when(command.upload(any(), any())).thenReturn(Image.builder().id(id).build());
        var own = MockMvcBuilders.standaloneSetup(new ImageController(command, query, new TorgImagesProperties(),
                (authentication, privileged) -> new ImageCaller("profile-of-" + authentication.getName(),
                        privileged))).build();

        own.perform(multipart("/api/images").file(file()).principal(user("ROLE_ORGA"))).andExpect(status().isCreated());

        verify(command).upload(any(), eq(new ImageCaller("profile-of-jane", true)));
    }

    @Test
    void privilegedRolesMakeTheCallerPrivileged() throws Exception {
        when(command.upload(any(), any())).thenReturn(Image.builder().id(id).build());

        mvc.perform(multipart("/api/images").file(file()).principal(user("ROLE_ADMIN"))).andExpect(status().isCreated());

        var caller = ArgumentCaptor.forClass(ImageCaller.class);
        verify(command).upload(any(), caller.capture());
        assertThat(caller.getValue().privileged()).isTrue();
    }

    @Test
    void invalidImagesAreReportedAsProblemDetail() throws Exception {
        when(command.upload(any(), any())).thenThrow(new InvalidImageException(List.of("too big", "wrong type")));

        mvc.perform(multipart("/api/images").file(file()).principal(user()))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.title").value("Invalid image"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("too big wrong type"))
                .andExpect(jsonPath("$.violations[0]").value("too big"))
                .andExpect(jsonPath("$.violations[1]").value("wrong type"));
    }

    @Test
    void uploadWithoutAnAuthenticatedUserIsUnauthorized() throws Exception {
        var anonymous = new AnonymousAuthenticationToken("key", "anonymous", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
        var unauthenticated = new TestingAuthenticationToken("jane", "n/a");
        unauthenticated.setAuthenticated(false);

        mvc.perform(multipart("/api/images").file(file())).andExpect(status().isUnauthorized());
        mvc.perform(multipart("/api/images").file(file()).principal(anonymous)).andExpect(status().isUnauthorized());
        mvc.perform(multipart("/api/images").file(file()).principal(unauthenticated)).andExpect(status().isUnauthorized());

        verifyNoInteractions(command);
    }

    @Test
    void otherPathsAreNotMapped() throws Exception {
        mvc.perform(multipart("/other").file(file()).principal(user())).andExpect(status().isNotFound());
    }
}
