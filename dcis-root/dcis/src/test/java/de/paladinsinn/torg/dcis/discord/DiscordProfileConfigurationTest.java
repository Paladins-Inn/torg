/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The profile {@code discord-bot} of the Helm chart switches the endpoint on and maps the properties {@code discord.bot.*}
 * of the mounted file to {@code dcis.discord.*} (ADR-027, ADR-038); without it the endpoint stays off.
 */
class DiscordProfileConfigurationTest {
    private static ApplicationContextRunner runner(final String profiles) {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withInitializer(context ->
                        context.getEnvironment().setConversionService(new ApplicationConversionService()))
                .withInitializer(new ConfigDataApplicationContextInitializer());
        return profiles == null ? runner : runner.withPropertyValues("spring.profiles.active=" + profiles);
    }

    @Test
    void theEndpointIsOffWithoutTheProfile() {
        runner(null).run(context -> {
            assertThat(context.getEnvironment().getProperty("dcis.discord.enabled")).isNull();
            assertThat(context.getEnvironment().getProperty("torg.notifications.discord.token")).isNull();
        });
    }

    @Test
    void theProfileMapsTheSecretsOfTheChartAndThePropertiesOfTheEndpoint() {
        runner("discord-bot").withPropertyValues("discord.bot.application-id=app-1",
                "discord.bot.public-key=00ff", "discord.bot.bot-token=token-1").run(context -> {
            var environment = context.getEnvironment();
            assertThat(environment.getProperty("dcis.discord.enabled")).isEqualTo("true");
            assertThat(environment.getProperty("dcis.discord.application-id")).isEqualTo("app-1");
            assertThat(environment.getProperty("dcis.discord.public-key")).isEqualTo("00ff");
            assertThat(environment.getProperty("dcis.discord.bot-token")).isEqualTo("token-1");
            assertThat(environment.getProperty("dcis.discord.commands-per-minute")).isEqualTo("10");
            assertThat(environment.getProperty("torg.notifications.discord.token"))
                    .as("the bot of the same application sends the notifications").isEqualTo("token-1");
        });
    }

    @Test
    void theInteractionsGetNoLanguageCookie() {
        runner(null).run(context -> assertThat(Binder.get(context.getEnvironment())
                .bind("torg.i18n.excluded-paths", Bindable.listOf(String.class)).get())
                .contains("/discord/**", "/images/**", "/webjars/**", "/actuator/**"));
    }

    @Test
    void theProfilePagesShowTheLinkSectionWithTheDefaultCommandOfTheBot() {
        runner(null).run(context -> {
            assertThat(context.getEnvironment().getProperty("torg.security.web.discord-link.enabled"))
                    .isEqualTo("true");
            assertThat(context.getEnvironment().getProperty("torg.security.web.discord-link-command"))
                    .as("the default of torg-security is /link").isNull();
        });
    }
}
