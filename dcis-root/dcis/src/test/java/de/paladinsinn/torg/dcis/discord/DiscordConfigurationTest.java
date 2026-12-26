/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The wiring of the endpoint (ADR-038): nothing without {@code dcis.discord.enabled}, the whole adapter with it, the
 * registration of the command on request, and a start that fails closed without a valid public key.
 */
class DiscordConfigurationTest {
    private final String publicKey = DiscordTestKeys.generate().publicKeyHex();

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withUserConfiguration(DiscordConfiguration.class, DiscordInteractionController.class)
                .withBean(DiscordLink.class, () -> mock(DiscordLink.class))
                .withBean(MeterRegistry.class, SimpleMeterRegistry::new)
                .withBean(RestClient.Builder.class, RestClient::builder)
                .withBean(JsonMapper.class, () -> JsonMapper.builder().build());
    }

    @Test
    void theEndpointIsAbsentWithoutTheSwitch() {
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(DiscordInteractionController.class);
            assertThat(context).doesNotHaveBean(DiscordInteractionDispatcher.class);
            assertThat(context).doesNotHaveBean(DiscordCommandRegistrar.class);
        });
    }

    @Test
    void theEndpointHasAllPartsWithTheSwitch() {
        runner().withPropertyValues("dcis.discord.enabled=true", "dcis.discord.application-id=app-1",
                "dcis.discord.bot-token=token", "dcis.discord.public-key=" + publicKey,
                "dcis.discord.commands-per-minute=3").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(DiscordInteractionController.class);
            assertThat(context).hasSingleBean(Ed25519SignatureVerifier.class);
            assertThat(context).hasSingleBean(DiscordInteractionDispatcher.class);
            assertThat(context).hasSingleBean(DiscordRateLimiter.class);
            assertThat(context).hasSingleBean(DiscordReplies.class);
            assertThat(context).hasSingleBean(DiscordCommandRegistrar.class);
            assertThat(context.getBean(DiscordProperties.class).getCommandsPerMinute()).isEqualTo(3);
        });
    }

    @Test
    void theCommandIsNotRegisteredOnRequest() {
        runner().withPropertyValues("dcis.discord.enabled=true", "dcis.discord.public-key=" + publicKey,
                "dcis.discord.register-commands=false").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(DiscordCommandRegistrar.class);
        });
    }

    @Test
    void theStartFailsWithoutAValidPublicKey() {
        runner().withPropertyValues("dcis.discord.enabled=true").run(context ->
                assertThat(context).hasFailed());
        runner().withPropertyValues("dcis.discord.enabled=true",
                "dcis.discord.public-key=" + HexFormat.of().formatHex(new byte[16])).run(context ->
                assertThat(context).hasFailed());
    }

    @Test
    void theDefaultsAreTheDocumentedOnes() {
        DiscordProperties properties = new DiscordProperties();

        assertThat(properties.isEnabled()).isFalse();
        assertThat(properties.isRegisterCommands()).isTrue();
        assertThat(properties.getApiBaseUrl()).isEqualTo("https://discord.com/api/v10");
        assertThat(properties.getMaxTimestampAge()).hasMinutes(5);
        assertThat(properties.getCommandsPerMinute()).isEqualTo(10);
        assertThat(properties.getMaxBodyBytes()).isEqualTo(64 * 1024);
    }
}
