/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import de.paladinsinn.torg.codex.discord.command.DiscordInteractionDispatcher;
import de.paladinsinn.torg.codex.discord.interaction.DiscordInteraction;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.InteractionResponse;
import de.paladinsinn.torg.codex.discord.security.Ed25519SignatureVerifier;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;

/**
 * Interactions endpoint that Discord calls for every slash command, autocomplete request and modal submission
 * (ADR-038). This is a webhook defined by Discord, not a public API of the Torg Codex.
 */
@Slf4j
@RestController
@ConditionalOnProperty(prefix = "torg.codex.discord", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class DiscordInteractionController {

    /** Path of the interactions endpoint, configured as interactions endpoint URL in the Discord application. */
    public static final String PATH = "/discord/interactions";
    static final String SIGNATURE_HEADER = "X-Signature-Ed25519";
    static final String TIMESTAMP_HEADER = "X-Signature-Timestamp";

    private final Ed25519SignatureVerifier verifier;
    private final DiscordInteractionDispatcher dispatcher;
    private final JsonMapper jsonMapper;
    private final DiscordProperties properties;

    /**
     * Verifies and answers an interaction. The request is checked in this order before the body is read: both
     * signature headers, then the announced size. The body is read with a limit, so that a chunked body without a
     * length cannot fill the memory either (CWE-770); only then the signature is verified.
     *
     * @param signature Ed25519 signature of timestamp and body
     * @param timestamp signed timestamp
     * @param request   the request with the raw body
     * @return the interaction response, {@code 401} for unsigned, forged, or replayed requests, {@code 413} for a body
     *         above the limit, {@code 400} for unreadable payloads
     */
    @PostMapping(path = PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<InteractionResponse> interactions(
            @RequestHeader(name = SIGNATURE_HEADER, required = false) final String signature,
            @RequestHeader(name = TIMESTAMP_HEADER, required = false) final String timestamp,
            final HttpServletRequest request) {
        if (signature == null || timestamp == null) {
            return rejected(HttpStatus.UNAUTHORIZED, "missing-signature");
        }
        int limit = properties.getMaxBodyBytes();
        if (request.getContentLengthLong() > limit) {
            return rejected(HttpStatus.CONTENT_TOO_LARGE, "body-too-large");
        }
        byte[] body;
        try {
            body = request.getInputStream().readNBytes(limit + 1);
        } catch (IOException unreadable) {
            return ResponseEntity.badRequest().build();
        }
        if (body.length > limit) {
            return rejected(HttpStatus.CONTENT_TOO_LARGE, "body-too-large");
        }
        if (!verifier.verify(signature, timestamp, body)) {
            return rejected(HttpStatus.UNAUTHORIZED, "invalid-signature");
        }
        DiscordInteraction interaction;
        try {
            interaction = jsonMapper.readValue(body, DiscordInteraction.class);
        } catch (JacksonException unreadable) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(dispatcher.dispatch(interaction));
    }

    private static ResponseEntity<InteractionResponse> rejected(final HttpStatus status, final String reason) {
        log.atInfo().addKeyValue("event.action", "discord-interaction-rejected")
                .addKeyValue("reason", reason).log("Discord interaction rejected");
        return ResponseEntity.status(status).build();
    }
}
