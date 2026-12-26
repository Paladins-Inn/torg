/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import de.paladinsinn.torg.dcis.discord.DiscordMessages.InteractionResponse;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The endpoint answers only a verified request: {@code 401} for an unsigned or forged one, {@code 413} for a body above
 * the limit (announced or chunked, CWE-770), {@code 400} for an unreadable payload, otherwise the answer of the
 * dispatcher. An oversized or unsigned request never reaches the verifier or the dispatcher.
 */
class DiscordInteractionControllerTest {
    private static final int LIMIT = 100;

    private final Ed25519SignatureVerifier verifier = mock(Ed25519SignatureVerifier.class);
    private final DiscordInteractionDispatcher dispatcher = mock(DiscordInteractionDispatcher.class);
    private final DiscordProperties properties = new DiscordProperties();
    private final DiscordInteractionController controller;

    DiscordInteractionControllerTest() {
        properties.setMaxBodyBytes(LIMIT);
        controller = new DiscordInteractionController(verifier, dispatcher, JsonMapper.builder().build(), properties);
    }

    private static byte[] bytes(final String json) {
        return json.getBytes(StandardCharsets.UTF_8);
    }

    private static ServletInputStream servletStream(final InputStream in) {
        return new ServletInputStream() {
            @Override
            public boolean isFinished() {
                return false;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setReadListener(final ReadListener listener) {
                throw new UnsupportedOperationException();
            }

            @Override
            public int read() throws IOException {
                return in.read();
            }

            @Override
            public int read(final byte[] buffer, final int offset, final int length) throws IOException {
                return in.read(buffer, offset, length);
            }
        };
    }

    /** A request whose body arrives without an announced length, like a chunked one. */
    private static HttpServletRequest request(final byte[] body, final long announcedLength) throws IOException {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getContentLengthLong()).thenReturn(announcedLength);
        when(request.getInputStream()).thenReturn(servletStream(new ByteArrayInputStream(body)));
        return request;
    }

    @Test
    void rejectsARequestWithoutBothSignatureHeadersBeforeReadingTheBody() throws IOException {
        HttpServletRequest request = request(bytes("{}"), 2);

        assertThat(controller.interactions(null, "1", request).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(controller.interactions("sig", null, request).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(request, never()).getInputStream();
        verify(verifier, never()).verify(any(), any(), any());
    }

    @Test
    void rejectsAnAnnouncedBodyAboveTheLimitWithoutReadingIt() throws IOException {
        HttpServletRequest request = request(bytes("{}"), LIMIT + 1);

        ResponseEntity<InteractionResponse> response = controller.interactions("sig", "1", request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
        verify(request, never()).getInputStream();
        verify(verifier, never()).verify(any(), any(), any());
    }

    @Test
    void rejectsAChunkedBodyAboveTheLimitAndReadsNoMoreThanTheLimitPlusOne() throws IOException {
        InputStream endless = new InputStream() {
            @Override
            public int read() {
                return 'x';
            }
        };
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getContentLengthLong()).thenReturn(-1L);
        when(request.getInputStream()).thenReturn(servletStream(endless));

        ResponseEntity<InteractionResponse> response = controller.interactions("sig", "1", request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
        verify(verifier, never()).verify(any(), any(), any());
        verify(dispatcher, never()).dispatch(any());
    }

    @Test
    void acceptsABodyOfExactlyTheLimit() throws IOException {
        byte[] body = new byte[LIMIT];
        java.util.Arrays.fill(body, (byte) ' ');
        when(verifier.verify("sig", "1", body)).thenReturn(false);

        ResponseEntity<InteractionResponse> response = controller.interactions("sig", "1", request(body, -1));

        assertThat(response.getStatusCode()).as("not too large, only unsigned").isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(verifier).verify("sig", "1", body);
    }

    @Test
    void rejectsABodyThatCannotBeRead() throws IOException {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getContentLengthLong()).thenReturn(-1L);
        when(request.getInputStream()).thenThrow(new IOException("connection reset"));

        assertThat(controller.interactions("sig", "1", request).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsARequestWithoutAValidSignature() throws IOException {
        byte[] body = bytes("{\"type\":1}");
        when(verifier.verify("sig", "1", body)).thenReturn(false);

        ResponseEntity<InteractionResponse> response = controller.interactions("sig", "1", request(body, body.length));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(dispatcher, never()).dispatch(any());
    }

    @Test
    void rejectsAnUnreadablePayloadAfterTheSignatureCheck() throws IOException {
        byte[] body = bytes("no json");
        when(verifier.verify("sig", "1", body)).thenReturn(true);

        ResponseEntity<InteractionResponse> response = controller.interactions("sig", "1", request(body, body.length));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(dispatcher, never()).dispatch(any());
    }

    @Test
    void answersAVerifiedInteractionWithTheAnswerOfTheDispatcher() throws IOException {
        byte[] body = bytes("{\"type\":1}");
        when(verifier.verify("sig", "1", body)).thenReturn(true);
        when(dispatcher.dispatch(any())).thenReturn(InteractionResponse.pong());

        ResponseEntity<InteractionResponse> response = controller.interactions("sig", "1", request(body, body.length));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().type()).isEqualTo(InteractionResponse.PONG);
    }
}
