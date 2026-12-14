/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n;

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

/**
 * Locale resolution, language headers and the {@link MessageLocalizer} for servlet web applications (ADR-044).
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

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new LanguageParamInterceptor(properties))
                .excludePathPatterns(properties.getExcludedPaths());
        registry.addInterceptor(new LanguageHeadersInterceptor())
                .excludePathPatterns(properties.getExcludedPaths());
    }
}
