/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TorgI18nAutoConfigurationTest {
    private final WebApplicationContextRunner web = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgI18nAutoConfiguration.class, WebMvcAutoConfiguration.class))
            .withUserConfiguration(AppConfiguration.class);

    @Configuration(proxyBeanMethods = false)
    static class AppConfiguration {
        @Bean
        MessageSource messageSource() {
            var messages = new ResourceBundleMessageSource();
            messages.setBasename("i18n/test");
            messages.setDefaultEncoding("UTF-8");
            messages.setFallbackToSystemLocale(false);
            return messages;
        }

        @Bean
        PageController pageController(MessageLocalizer localizer) {
            return new PageController(localizer);
        }
    }

    @RestController
    record PageController(MessageLocalizer localizer) {
        @GetMapping("/page")
        String page() {
            return localizer.lookup("plain") + "|" + LocaleContextHolder.getLocale().toLanguageTag();
        }

        @GetMapping("/images/pic")
        String image() {
            return "image";
        }
    }

    private MockMvc mvc(org.springframework.context.ApplicationContext context) {
        return MockMvcBuilders.webAppContextSetup((WebApplicationContext) context).build();
    }

    @Test
    void registersTheBeansOfAServletApplication() {
        web.run(context -> {
            assertThat(context).hasSingleBean(MessageLocalizer.class).hasSingleBean(TorgI18nProperties.class);
            assertThat(context.getBean("localeResolver")).isInstanceOf(TorgLocaleResolver.class);
        });
    }

    @Test
    void doesNothingOutsideServletApplications() {
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(TorgI18nAutoConfiguration.class))
                .run(context -> assertThat(context).doesNotHaveBean(MessageLocalizer.class));
    }

    @Test
    void backsOffForApplicationDefinedBeans() {
        web.withBean("localeResolver", LocaleResolver.class, () -> new TorgLocaleResolver(new TorgI18nProperties()) {
        }).withBean(MessageLocalizer.class, () -> new MessageLocalizer(null, null) {
        }).run(context -> {
            assertThat(context.getBean("localeResolver").getClass()).isNotEqualTo(TorgLocaleResolver.class);
            assertThat(context.getBean(MessageLocalizer.class).getClass()).isNotEqualTo(MessageLocalizer.class);
        });
    }

    @Test
    void resolvesTheLanguageFromTheRequestAndAnnouncesIt() {
        web.run(context -> {
            mvc(context).perform(get("/page").header("Accept-Language", "de-DE,de;q=0.9"))
                    .andExpect(status().isOk())
                    .andExpect(content().string("Einfacher Text|de"))
                    .andExpect(header().string("Content-Language", "de"))
                    .andExpect(header().stringValues("Vary", "Accept-Language", "Cookie"));
            mvc(context).perform(get("/page"))
                    .andExpect(content().string("Plain text|en-GB"))
                    .andExpect(header().string("Content-Language", "en-GB"));
        });
    }

    @Test
    void theCookieIsUsedAndTheLangParameterSwitchesAndRemembersTheLanguage() {
        web.run(context -> {
            mvc(context).perform(get("/page").cookie(new Cookie("TORG_LANG", "de")))
                    .andExpect(content().string("Einfacher Text|de"));

            var result = mvc(context).perform(get("/page").param("lang", "de").header("Accept-Language", "fr"))
                    .andExpect(content().string("Einfacher Text|de"))
                    .andExpect(header().string("Content-Language", "de"))
                    .andReturn();
            assertThat(result.getResponse().getHeader("Set-Cookie")).contains("TORG_LANG=de", "SameSite=Lax");
            assertThat(result.getRequest().getSession(false)).isNull();
        });
    }

    @Test
    void theAliasParameterHlSwitchesTheLanguageAndLangWinsIfBothAreGiven() {
        web.run(context -> {
            mvc(context).perform(get("/page").param("hl", "de").header("Accept-Language", "fr"))
                    .andExpect(content().string("Einfacher Text|de"))
                    .andExpect(header().string("Content-Language", "de"));
            mvc(context).perform(get("/page").param("lang", "de").param("hl", "fr"))
                    .andExpect(header().string("Content-Language", "de"));
        });
    }

    @Test
    void unsupportedLangParametersAreIgnored() {
        web.run(context -> {
            var result = mvc(context).perform(get("/page").param("lang", "xx").cookie(new Cookie("TORG_LANG", "de")))
                    .andExpect(content().string("Einfacher Text|de"))
                    .andReturn();
            assertThat(result.getResponse().getHeader("Set-Cookie")).isNull();
        });
    }

    @Test
    void excludedPathsGetNeitherHeadersNorLanguageSwitching() {
        web.run(context -> {
            var result = mvc(context).perform(get("/images/pic").param("lang", "de"))
                    .andExpect(status().isOk())
                    .andReturn();
            assertThat(result.getResponse().getHeader("Content-Language")).isNull();
            assertThat(result.getResponse().getHeader("Vary")).isNull();
            assertThat(result.getResponse().getHeader("Set-Cookie")).isNull();
        });
    }

    @Test
    void propertiesCanBeConfigured() {
        web.withPropertyValues("torg.i18n.supported-locales=de,fr", "torg.i18n.default-locale=de",
                "torg.i18n.time-zone=UTC", "torg.i18n.cookie-name=L", "torg.i18n.param-name=l",
                "torg.i18n.excluded-paths=/none").run(context -> {
            var properties = context.getBean(TorgI18nProperties.class);
            assertThat(properties.getSupportedLocales()).extracting(java.util.Locale::toLanguageTag).containsExactly("de", "fr");
            assertThat(properties.getTimeZone()).isEqualTo(java.time.ZoneId.of("UTC"));
            mvc(context).perform(get("/page").param("l", "fr"))
                    .andExpect(header().string("Content-Language", "fr"));
            mvc(context).perform(get("/page")).andExpect(header().string("Content-Language", "de"));
        });
    }

    @Test
    void withoutADispatcherMappingTheInterceptorsLeaveForeignResolversAlone() {
        web.withBean("localeResolver", LocaleResolver.class, () -> new org.springframework.web.servlet.i18n.FixedLocaleResolver(java.util.Locale.FRENCH))
                .run(context -> mvc(context).perform(get("/page").param("lang", "de"))
                        .andExpect(content().string("Plain text|fr")));
    }
}
