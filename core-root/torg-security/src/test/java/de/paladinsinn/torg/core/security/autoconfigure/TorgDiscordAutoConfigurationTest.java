/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.discord.DiscordBotProperties;
import de.paladinsinn.torg.core.security.discord.DiscordCommandRegistrar;
import de.paladinsinn.torg.core.security.discord.DiscordCommands;
import de.paladinsinn.torg.core.security.discord.DiscordInteractionController;
import de.paladinsinn.torg.core.security.discord.DiscordMessages.InteractionResponse;
import de.paladinsinn.torg.core.security.discord.DiscordMessagingPort;
import de.paladinsinn.torg.core.security.discord.DiscordRateLimiter;
import de.paladinsinn.torg.core.security.discord.DiscordRestClientAdapter;
import de.paladinsinn.torg.core.test.discord.DiscordTestKeys;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ContextConsumer;
import org.springframework.boot.test.context.assertj.AssertableWebApplicationContext;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The wiring of the shared Discord adapter (ADR-038, SE06) in an application whose own filter chain denies everything:
 * nothing without the opt-in; only the filter chain with the opt-in alone; the endpoint with the configured bot, reached
 * without a login and without a session, but only with a valid signature over the raw body; and a start that fails
 * closed without a valid public key.
 */
@ExtendWith(OutputCaptureExtension.class)
class TorgDiscordAutoConfigurationTest {
    private static final DiscordTestKeys KEYS = DiscordTestKeys.generate();
    private static final String PING = "{\"type\":1}";
    private static final String TOKEN = "bot-secret";

    private final DiscordCommands commands = mock(DiscordCommands.class);

    @EnableWebMvc
    @EnableWebSecurity
    @Configuration(proxyBeanMethods = false)
    static class Application {
        @Bean
        SecurityFilterChain applicationChain(final HttpSecurity http) {
            return http.authorizeHttpRequests(authorize -> authorize.anyRequest().denyAll()).build();
        }

        @Bean
        JsonMapper jsonMapper() {
            return JsonMapper.builder().build();
        }
    }

    private static WebApplicationContextRunner application() {
        return new WebApplicationContextRunner().withUserConfiguration(Application.class)
                .withConfiguration(AutoConfigurations.of(TorgDiscordAutoConfiguration.class));
    }

    private static WebApplicationContextRunner optedIn() {
        return application().withPropertyValues("torg.security.discord.enabled=true");
    }

    private WebApplicationContextRunner withBot(final String publicKey) {
        when(commands.dispatch(any())).thenReturn(InteractionResponse.pong());
        return optedIn().withBean(RestClient.Builder.class, RestClient::builder)
                .withBean(DiscordCommands.class, () -> commands)
                .withBean(DiscordBotProperties.class, () -> {
                    DiscordBotProperties properties = new DiscordBotProperties();
                    properties.setPublicKey(publicKey);
                    properties.setBotToken(TOKEN);
                    properties.setCommandsPerMinute(1);
                    return properties;
                });
    }

    /** Runs a check against the endpoint of a configured bot. */
    private void endpoint(final EndpointCheck check) {
        ContextConsumer<AssertableWebApplicationContext> consumer = context -> check.check(mvc(context));
        withBot(KEYS.publicKeyHex()).run(consumer);
    }

    @FunctionalInterface
    private interface EndpointCheck {
        void check(MockMvc mvc) throws Exception;
    }

    private static MockMvc mvc(final AssertableWebApplicationContext context) {
        return MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class)).build();
    }

    private static MockHttpServletRequestBuilder request(final String body) {
        return post(DiscordInteractionController.PATH).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static MockHttpServletRequestBuilder signed(final DiscordTestKeys keys, final String timestamp,
                                                        final String signedBody, final String sentBody) {
        return request(sentBody).header(DiscordInteractionController.TIMESTAMP_HEADER, timestamp)
                .header(DiscordInteractionController.SIGNATURE_HEADER,
                        keys.sign(timestamp, signedBody.getBytes(StandardCharsets.UTF_8)));
    }

    private static String now() {
        return Long.toString(Instant.now().getEpochSecond());
    }

    @Test
    void withoutTheOptInNothingIsWired() {
        application().withBean(DiscordBotProperties.class, DiscordBotProperties::new).run(context -> {
            assertThat(context).hasNotFailed().doesNotHaveBean(TorgDiscordAutoConfiguration.class)
                    .doesNotHaveBean(DiscordInteractionController.class);
            mvc(context).perform(request(PING)).andExpect(status().isForbidden());
        });
    }

    @Test
    void anApplicationWithoutAWebServerHasNoEndpoint() {
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(TorgDiscordAutoConfiguration.class))
                .withPropertyValues("torg.security.discord.enabled=true")
                .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(SecurityFilterChain.class));
    }

    @Test
    void withoutTheBotThePathIsMissingAndNoLoginIsDemanded() {
        optedIn().run(context -> {
            assertThat(context).hasNotFailed().doesNotHaveBean(DiscordInteractionController.class)
                    .doesNotHaveBean(DiscordRateLimiter.class).doesNotHaveBean(DiscordMessagingPort.class)
                    .doesNotHaveBean(DiscordCommandRegistrar.class);
            mvc(context).perform(request(PING)).andExpect(status().isNotFound());
            mvc(context).perform(post("/other")).andExpect(status().isForbidden());
        });
    }

    @Test
    void theBotGetsAllPartsWithTheRestClientOfTheApplication() {
        withBot(KEYS.publicKeyHex()).run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(DiscordInteractionController.class)
                    .hasSingleBean(DiscordCommandRegistrar.class).hasSingleBean(DiscordRateLimiter.class);
            assertThat(context.getBean(DiscordMessagingPort.class)).isInstanceOf(DiscordRestClientAdapter.class);
            DiscordRateLimiter limiter = context.getBean(DiscordRateLimiter.class);
            assertThat(limiter.tryAcquire("1")).isTrue();
            assertThat(limiter.tryAcquire("1")).as("the limit of the properties").isFalse();
        });
    }

    @Test
    void theStartFailsWithoutAValidPublicKey() {
        withBot("").run(context -> assertThat(context).hasFailed());
        withBot(HexFormat.of().formatHex(new byte[16])).run(context -> assertThat(context).hasFailed());
    }

    @Test
    void aSignedRequestIsAnsweredWithoutALoginAndWithoutASession() {
        endpoint(mvc -> {
            var answer = mvc.perform(signed(KEYS, now(), PING, PING)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.type").value(1)).andReturn();

            assertThat(answer.getRequest().getSession(false)).isNull();
            assertThat(answer.getResponse().getCookies()).isEmpty();
        });
    }

    @Test
    void everyUnsignedForgedOrReplayedRequestGetsTheSameBareAnswer(final CapturedOutput output) {
        String old = Long.toString(Instant.now().minusSeconds(600).getEpochSecond());
        endpoint(mvc -> {
            for (MockHttpServletRequestBuilder forged : new MockHttpServletRequestBuilder[] {
                request(PING),
                request("no json"),
                request(PING).header(DiscordInteractionController.TIMESTAMP_HEADER, now()),
                request(PING).header(DiscordInteractionController.SIGNATURE_HEADER, "00"),
                signed(DiscordTestKeys.generate(), now(), PING, PING),
                signed(KEYS, now(), PING, "{\"type\":2}"),
                // The signature covers the raw body: the same JSON with another layout is another body.
                signed(KEYS, now(), PING, "{ \"type\": 1 }"),
                signed(KEYS, now(), PING, "no json"),
                signed(KEYS, old, PING, PING),
                signed(KEYS, Long.toString(Long.MAX_VALUE), PING, PING)}) {
                var answer = mvc.perform(forged).andExpect(status().isUnauthorized())
                        .andExpect(content().string("")).andReturn();
                assertThat(answer.getRequest().getSession(false)).isNull();
            }
            verifyNoInteractions(commands);
        });
        assertThat(output.getAll()).contains("Discord interaction rejected").doesNotContain(TOKEN);
    }

    @Test
    void aSignedBodyAboveTheLimitOrWithoutJsonIsRefused() {
        endpoint(mvc -> {
            String large = "{\"type\":1,\"padding\":\"" + "x".repeat(64 * 1024) + "\"}";
            mvc.perform(signed(KEYS, now(), large, large)).andExpect(status().is(413));
            mvc.perform(signed(KEYS, now(), "no json", "no json")).andExpect(status().isBadRequest());
            verifyNoInteractions(commands);
        });
    }

    @Test
    void theChainMatchesOnlyItsOwnPath() {
        endpoint(mvc -> {
            mvc.perform(get(DiscordInteractionController.PATH)).andExpect(status().isMethodNotAllowed());
            mvc.perform(post("/discord/unknown")).andExpect(status().isNotFound());
            mvc.perform(get("/discordant")).andExpect(status().isForbidden());
            mvc.perform(post("/other")).andExpect(status().isForbidden());
            mvc.perform(post("/other/discord/interactions")).andExpect(status().isForbidden());
        });
    }

    @Test
    void theCommandsReceiveTheVerifiedInteraction() {
        endpoint(mvc -> {
            clearInvocations(commands);
            mvc.perform(signed(KEYS, now(), PING, PING)).andExpect(status().isOk());
            verify(commands).dispatch(any());
        });
    }
}
