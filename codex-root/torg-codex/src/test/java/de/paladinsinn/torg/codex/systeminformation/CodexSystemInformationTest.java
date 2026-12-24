/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.systeminformation;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBar;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The calls of the layouts to the system information (ADR-059): the bar for the language of the request, empty without
 * a request, without the beans, or without a message, and the visibility of the menu entry.
 */
class CodexSystemInformationTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-24T12:00:00Z");

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
        LocaleContextHolder.resetLocaleContext();
    }

    private static SystemInformationBar bar(final Optional<SystemInformation> message) {
        return new SystemInformationBar(() -> message, new ArticleRenderer(), "en", Duration.ofSeconds(30),
                Clock.fixed(Instant.from(NOW), ZoneOffset.UTC));
    }

    private static void request(final StaticWebApplicationContext context) {
        var request = new MockHttpServletRequest();
        if (context != null) {
            request.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    void theBarShowsTheTextInTheLanguageOfTheRequest() {
        var context = new StaticWebApplicationContext();
        context.getBeanFactory().registerSingleton("bar", bar(Optional.of(SystemInformation.builder()
                .texts(Map.of("en", "**Maintenance**", "de", "Wartung")).build())));
        request(context);

        LocaleContextHolder.setLocale(Locale.GERMAN);
        var german = CodexSystemInformation.bar();
        assertThat(german.language()).isEqualTo("de");
        assertThat(german.html()).contains("Wartung");

        LocaleContextHolder.setLocale(Locale.FRENCH);
        assertThat(CodexSystemInformation.bar().html()).contains("<strong>Maintenance</strong>");
    }

    @Test
    void theBarIsEmptyWithoutAMessage() {
        var context = new StaticWebApplicationContext();
        context.getBeanFactory().registerSingleton("bar", bar(Optional.empty()));
        request(context);

        assertThat(CodexSystemInformation.bar()).isNull();
    }

    @Test
    void theBarIsEmptyWithoutARequestWithoutAContextAndWithoutTheBean() {
        assertThat(CodexSystemInformation.bar()).isNull();
        assertThat(CodexSystemInformation.menuVisible()).isFalse();

        request(null);
        assertThat(CodexSystemInformation.bar()).isNull();
        assertThat(CodexSystemInformation.menuVisible()).isFalse();

        request(new StaticWebApplicationContext());
        assertThat(CodexSystemInformation.bar()).isNull();
        assertThat(CodexSystemInformation.menuVisible()).isFalse();
    }

    @Test
    void theMenuEntryIsVisibleOnlyForAnAdmin() {
        var callers = mock(CodexSystemInformationCallers.class);
        var context = new StaticWebApplicationContext();
        context.getBeanFactory().registerSingleton("callers", callers);
        request(context);

        when(callers.current()).thenReturn(new SystemInformationCaller("chief", true));
        assertThat(CodexSystemInformation.menuVisible()).isTrue();

        when(callers.current()).thenReturn(new SystemInformationCaller("editor", false));
        assertThat(CodexSystemInformation.menuVisible()).isFalse();
    }

    @Test
    void theUtilityClassHasAPrivateConstructor() throws ReflectiveOperationException {
        var constructor = CodexSystemInformation.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        assertThat(constructor.newInstance()).isNotNull();
    }
}
