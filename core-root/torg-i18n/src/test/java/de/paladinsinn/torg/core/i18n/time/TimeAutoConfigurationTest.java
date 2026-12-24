/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.time;

import de.paladinsinn.torg.core.i18n.TorgI18nAutoConfiguration;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The time functions of the auto-configuration of torg-i18n (ADR-044). */
class TimeAutoConfigurationTest {
    private final WebApplicationContextRunner web = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgI18nAutoConfiguration.class, WebMvcAutoConfiguration.class))
            .withUserConfiguration(AppConfiguration.class);

    @Configuration(proxyBeanMethods = false)
    static class AppConfiguration {
        @Bean
        ZoneController zoneController(UserTime time) {
            return new ZoneController(time);
        }
    }

    @RestController
    record ZoneController(UserTime time) {
        @GetMapping("/zone")
        String zone() {
            return time.zoneId();
        }
    }

    private MockMvc mvc(ApplicationContext context) {
        return MockMvcBuilders.webAppContextSetup((WebApplicationContext) context).build();
    }

    @Test
    void registersTheTimeBeans() {
        web.run(context -> {
            assertThat(context).hasSingleBean(UserTime.class);
            assertThat(context.getBean(TimeZoneResolver.class)).isInstanceOf(TorgTimeZoneResolver.class);
            assertThat(context.getBean(TorgI18nProperties.class).getTimeZone()).isEqualTo(ZoneId.of("UTC"));
            assertThat(context.getBean(TorgI18nProperties.class).getTimeZoneCookieName()).isEqualTo("TORG_TZ");
        });
    }

    @Test
    void resolvesTheZoneFromTheBrowserCookieOrTheDefault() {
        web.run(context -> {
            mvc(context).perform(get("/zone").cookie(new Cookie("TORG_TZ", "Europe%2FBerlin")))
                    .andExpect(content().string("Europe/Berlin"));
            mvc(context).perform(get("/zone")).andExpect(content().string("UTC"));
        });
    }

    @Test
    void theProvidersOfTheApplicationWinInTheirOrder() {
        web.withBean("second", UserTimeZoneProvider.class, () -> new Ordered(2, "Asia/Tokyo"))
                .withBean("first", UserTimeZoneProvider.class, () -> new Ordered(1, "America/Chicago"))
                .run(context -> mvc(context).perform(get("/zone").cookie(new Cookie("TORG_TZ", "Europe%2FBerlin")))
                        .andExpect(content().string("America/Chicago")));
    }

    @Test
    void theDefaultZoneAndTheCookieNameCanBeConfigured() {
        web.withPropertyValues("torg.i18n.time-zone=Europe/Berlin", "torg.i18n.time-zone-cookie-name=TZ")
                .run(context -> {
                    mvc(context).perform(get("/zone")).andExpect(content().string("Europe/Berlin"));
                    mvc(context).perform(get("/zone").cookie(new Cookie("TZ", "Asia%2FTokyo")))
                            .andExpect(content().string("Asia/Tokyo"));
                });
    }

    @Test
    void usesTheClockOfTheApplication() {
        web.withBean(Clock.class, () -> Clock.fixed(Instant.parse("2030-05-01T10:00:00Z"), ZoneOffset.UTC))
                .run(context -> assertThat(context.getBean(UserTime.class).today()).isEqualTo(LocalDate.of(2030, 5, 1)));
    }

    @Test
    void backsOffForApplicationDefinedBeans() {
        var time = new UserTime(request -> ZoneId.of("UTC"), new TorgI18nProperties(), Clock.systemUTC());
        web.withBean(TimeZoneResolver.class, () -> request -> ZoneId.of("Asia/Tokyo"))
                .withBean(UserTime.class, () -> time)
                .run(context -> {
                    assertThat(context.getBean(TimeZoneResolver.class)).isNotInstanceOf(TorgTimeZoneResolver.class);
                    assertThat(context.getBean(UserTime.class)).isSameAs(time);
                });
    }

    @Test
    void servesTheScriptThatStoresTheZoneOfTheBrowser() {
        web.run(context -> mvc(context).perform(get("/torg/js/time-zone.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Intl.DateTimeFormat().resolvedOptions().timeZone")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("'TORG_TZ'"))));
    }

    @Order
    record Ordered(int order, String zone) implements UserTimeZoneProvider, org.springframework.core.Ordered {
        @Override
        public Optional<String> timeZoneId(jakarta.servlet.http.HttpServletRequest request) {
            return Optional.of(zone);
        }

        @Override
        public int getOrder() {
            return order;
        }
    }
}
