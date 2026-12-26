/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import de.paladinsinn.torg.codex.discord.command.DiscordInteractionDispatcher;
import de.paladinsinn.torg.codex.discord.security.Ed25519SignatureVerifier;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The interactions endpoint reads a bounded body only (CWE-770, ADR-038): it refuses an unsigned request before it
 * reads the body, a body whose announced size is above the limit, and a chunked body that grows above the limit; only
 * then it verifies the signature and parses the payload.
 */
@ExtendWith(MockitoExtension.class)
class DiscordInteractionControllerBodyLimitTest {
    private static final int LIMIT = 16;
    private static final String SIGNATURE = "00";
    private static final String TIMESTAMP = "1";

    @Mock
    private Ed25519SignatureVerifier verifier;
    @Mock
    private DiscordInteractionDispatcher dispatcher;
    private DiscordInteractionController controller;

    @BeforeEach
    void setUp() {
        DiscordProperties properties = new DiscordProperties();
        properties.setMaxBodyBytes(LIMIT);
        controller = new DiscordInteractionController(verifier, dispatcher, JsonMapper.builder().build(), properties);
    }

    private static MockHttpServletRequest request(final String body, final boolean announced) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", DiscordInteractionController.PATH) {
            @Override
            public long getContentLengthLong() {
                return announced ? super.getContentLengthLong() : -1;
            }
        };
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        return request;
    }

    @Test
    void theDefaultLimitIsSixtyFourKibibytes() {
        assertThat(new DiscordProperties().getMaxBodyBytes()).isEqualTo(64 * 1024);
    }

    @Test
    void anUnsignedRequestIsRefusedBeforeItsBodyIsRead() {
        HttpServletRequest request = mock(HttpServletRequest.class);

        assertThat(controller.interactions(null, TIMESTAMP, request).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(controller.interactions(SIGNATURE, null, request).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        verifyNoInteractions(request, verifier, dispatcher);
    }

    @Test
    void anAnnouncedBodyAboveTheLimitIsRefusedUnread() {
        assertThat(controller.interactions(SIGNATURE, TIMESTAMP, request("x".repeat(LIMIT + 1), true))
                .getStatusCode()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
        verifyNoInteractions(verifier, dispatcher);
    }

    @Test
    void aChunkedBodyAboveTheLimitIsRefusedAfterTheLimitPlusOneByte() {
        assertThat(controller.interactions(SIGNATURE, TIMESTAMP, request("x".repeat(LIMIT * 4), false))
                .getStatusCode()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
        verifyNoInteractions(verifier, dispatcher);
    }

    @Test
    void anUnreadableStreamIsABadRequest() throws IOException {
        HttpServletRequest request = mock(HttpServletRequest.class);
        ServletInputStream stream = mock(ServletInputStream.class);
        when(request.getContentLengthLong()).thenReturn(-1L);
        when(request.getInputStream()).thenReturn(stream);
        when(stream.readNBytes(LIMIT + 1)).thenThrow(new IOException("synthetic"));

        assertThat(controller.interactions(SIGNATURE, TIMESTAMP, request).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(verifier, dispatcher);
    }

    @Test
    void aBodyAtTheLimitIsVerifiedAndAForgedOneRefused() {
        String body = "{\"type\":1}";
        when(verifier.verify(eq(SIGNATURE), eq(TIMESTAMP), any())).thenReturn(false);

        assertThat(controller.interactions(SIGNATURE, TIMESTAMP, request(body, false)).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(verifier).verify(SIGNATURE, TIMESTAMP, body.getBytes(StandardCharsets.UTF_8));
        verifyNoInteractions(dispatcher);
    }

    @Test
    void aSignedBodyIsDispatchedAndAnUnreadableOneIsABadRequest() {
        when(verifier.verify(eq(SIGNATURE), eq(TIMESTAMP), any())).thenReturn(true);

        assertThat(controller.interactions(SIGNATURE, TIMESTAMP, request("{\"type\":1}", true)).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        verify(dispatcher).dispatch(any());
        assertThat(controller.interactions(SIGNATURE, TIMESTAMP, request("not json", true)).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
