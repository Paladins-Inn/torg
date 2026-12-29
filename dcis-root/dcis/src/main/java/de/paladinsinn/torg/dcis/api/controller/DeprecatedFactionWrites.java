/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Set;

/**
 * Marks the writing operations of the faction resource as deprecated (ADR-008, ADR-043): the Torg Codex leads the factions,
 * and its next event overwrites a change. Every response of them, also an error, carries the headers {@code Deprecation}
 * (RFC 9745) and {@code Sunset} (RFC 8594). The XP balance stays with the DCIS, so its operations are not deprecated.
 */
@Configuration(proxyBeanMethods = false)
public class DeprecatedFactionWrites implements WebMvcConfigurer, HandlerInterceptor {
    /** The date of the deprecation (2026-12-29T00:00:00Z) as a structured field. */
    static final String DEPRECATION = "@1798502400";
    /** The date after which the operations may be removed. */
    static final String SUNSET = "Sat, 31 Jul 2027 00:00:00 GMT";
    private static final Set<Class<?>> CONTROLLERS = Set.of(FactionApiController.class, FactionImageApiController.class);

    @Override
    public void addInterceptors(final InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns(FactionApiController.BASE, FactionApiController.BASE + "/**");
    }

    @Override
    public boolean preHandle(final HttpServletRequest request, final HttpServletResponse response, final Object handler) {
        if (!HttpMethod.GET.matches(request.getMethod()) && !HttpMethod.HEAD.matches(request.getMethod())
                && handler instanceof HandlerMethod method && CONTROLLERS.contains(method.getBeanType())) {
            response.setHeader("Deprecation", DEPRECATION);
            response.setHeader("Sunset", SUNSET);
        }
        return true;
    }
}
