/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.message;

import de.paladinsinn.torg.core.application.message.ToastTexts;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Clock;

/**
 * The delivery of the toasts to the user of a request (ADR-024) in every servlet application that uses the shared
 * layout parts.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(TorgMessagesProperties.class)
public class TorgMessagesAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    UserToasts torgUserToasts(final ObjectProvider<ToastTexts> texts, final ObjectProvider<Clock> clock,
                              final TorgMessagesProperties properties) {
        return new UserToasts(texts.orderedStream().toList(), clock.getIfAvailable(Clock::systemUTC),
                properties.isAllResults());
    }

    @Bean
    WebMvcConfigurer torgUserToastConfigurer(final UserToasts toasts) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(final InterceptorRegistry registry) {
                registry.addInterceptor(new UserToastInterceptor(toasts));
            }
        };
    }
}
