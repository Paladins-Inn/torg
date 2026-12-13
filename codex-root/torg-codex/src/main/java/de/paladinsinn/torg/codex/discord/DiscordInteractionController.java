/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import de.paladinsinn.torg.codex.discord.command.DiscordInteractionDispatcher;
import de.paladinsinn.torg.codex.discord.interaction.DiscordInteraction;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.InteractionResponse;
import de.paladinsinn.torg.codex.discord.security.Ed25519SignatureVerifier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Interactions endpoint that Discord calls for every slash command, autocomplete request and modal submission
 * (ADR-038). This is a webhook defined by Discord, not a public API of the Torg Codex.
 */
@Slf4j
@RestController
@ConditionalOnProperty(prefix = "torg.codex.discord", name = "enabled", havingValue = "true")
public class DiscordInteractionController {

    /** Path of the interactions endpoint, configured as interactions endpoint URL in the Discord application. */
    public static final String PATH = "/discord/interactions";
    static final String SIGNATURE_HEADER = "X-Signature-Ed25519";
    static final String TIMESTAMP_HEADER = "X-Signature-Timestamp";

    private final Ed25519SignatureVerifier verifier;
    private final DiscordInteractionDispatcher dispatcher;
    private final JsonMapper jsonMapper;

    /**
     * @param verifier   signature verifier
     * @param dispatcher interaction dispatcher
     * @param jsonMapper JSON mapper
     */
    public DiscordInteractionController(final Ed25519SignatureVerifier verifier,
                                        final DiscordInteractionDispatcher dispatcher,
                                        final JsonMapper jsonMapper) {
        this.verifier = verifier;
        this.dispatcher = dispatcher;
        this.jsonMapper = jsonMapper;
    }

    /**
     * Verifies and answers an interaction.
     *
     * @param signature Ed25519 signature of timestamp and body
     * @param timestamp signed timestamp
     * @param body      raw request body
     * @return the interaction response, {@code 401} for unsigned or replayed requests, {@code 400} for unreadable
     *         payloads
     */
    @PostMapping(path = PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<InteractionResponse> interactions(
            @RequestHeader(name = SIGNATURE_HEADER, required = false) final String signature,
            @RequestHeader(name = TIMESTAMP_HEADER, required = false) final String timestamp,
            @RequestBody final byte[] body) {
        if (!verifier.verify(signature, timestamp, body)) {
            log.atInfo().addKeyValue("event.action", "discord-interaction-rejected")
                    .addKeyValue("reason", "invalid-signature").log("Discord interaction rejected");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        DiscordInteraction interaction;
        try {
            interaction = jsonMapper.readValue(body, DiscordInteraction.class);
        } catch (JacksonException unreadable) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(dispatcher.dispatch(interaction));
    }
}
