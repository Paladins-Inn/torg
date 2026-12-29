/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

import de.paladinsinn.torg.core.i18n.consent.CookieConsentController;
import de.paladinsinn.torg.core.i18n.consent.CookieConsentInterceptor;
import de.paladinsinn.torg.core.i18n.consent.CookieSettingsPage;
import de.paladinsinn.torg.core.i18n.time.TimeZoneResolver;
import de.paladinsinn.torg.core.i18n.time.TorgTimeZoneResolver;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.core.i18n.time.UserTimeZoneProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Clock;

/**
 * Locale resolution, language headers, the {@link MessageLocalizer}, the time zone resolution
 * ({@link TimeZoneResolver}), the cookie consent (ADR-067), and the time functions of the web UI ({@link UserTime}) for servlet web applications
 * (ADR-044). {@link UserTime} uses the {@link Clock} bean of the application, else the system clock in UTC.
 * Runs before Spring MVC's own configuration so the {@code localeResolver} bean defined here wins.
 */
@AutoConfiguration(beforeName = "org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@org.springframework.boot.autoconfigure.condition.ConditionalOnClass(DispatcherServlet.class)
@EnableConfigurationProperties(TorgI18nProperties.class)
public class TorgI18nAutoConfiguration implements WebMvcConfigurer {
    private final TorgI18nProperties properties;

    TorgI18nAutoConfiguration(TorgI18nProperties properties) {
        this.properties = properties;
    }

    @Bean(name = DispatcherServlet.LOCALE_RESOLVER_BEAN_NAME)
    @ConditionalOnMissingBean(name = DispatcherServlet.LOCALE_RESOLVER_BEAN_NAME)
    LocaleResolver torgLocaleResolver() {
        return new TorgLocaleResolver(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    MessageLocalizer messageLocalizer(MessageSource messageSource) {
        return new MessageLocalizer(messageSource, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    TimeZoneResolver timeZoneResolver(ObjectProvider<UserTimeZoneProvider> providers) {
        return new TorgTimeZoneResolver(properties, providers.orderedStream().toList());
    }

    @Bean
    @ConditionalOnMissingBean
    UserTime userTime(TimeZoneResolver timeZoneResolver, ObjectProvider<Clock> clock) {
        return new UserTime(timeZoneResolver, properties, clock.getIfAvailable(Clock::systemUTC));
    }

    @Bean
    @ConditionalOnMissingBean
    CookieConsentController cookieConsentController(ObjectProvider<CookieSettingsPage> pages) {
        return new CookieConsentController(properties, pages.orderedStream().toList());
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new LanguageParamInterceptor(properties))
                .excludePathPatterns(properties.getExcludedPaths());
        registry.addInterceptor(new CookieConsentInterceptor(properties))
                .excludePathPatterns(properties.getExcludedPaths());
        registry.addInterceptor(new LanguageHeadersInterceptor())
                .excludePathPatterns(properties.getExcludedPaths());
    }
}
