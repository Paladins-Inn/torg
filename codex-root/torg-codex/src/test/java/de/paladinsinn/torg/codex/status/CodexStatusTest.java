/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.status;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The footer of the Torg Codex links the status page of {@code torg.codex.status-url} in a new tab, and shows no link
 * without an address.
 */
class CodexStatusTest {
    private static final String ADDRESS = "https://status.example.test/synthetic";

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static void request(final String statusUrl) {
        var context = new StaticWebApplicationContext();
        if (statusUrl != null) {
            var properties = new CodexStatusProperties();
            properties.setStatusUrl(statusUrl);
            context.getBeanFactory().registerSingleton("status", properties);
        }
        var request = new MockHttpServletRequest();
        request.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private static String footer() {
        var output = new StringOutput();
        TemplateEngine.createPrecompiled(ContentType.Html).render("codex/layout/footer.jte", Map.of(), output);
        return output.toString();
    }

    @Test
    void theAddressIsEmptyByDefaultAndBoundFromTheProperty() {
        var runner = new ApplicationContextRunner().withUserConfiguration(CodexStatusConfiguration.class);

        runner.run(context -> assertThat(context.getBean(CodexStatusProperties.class).getStatusUrl()).isEmpty());
        runner.withPropertyValues("torg.codex.status-url=" + ADDRESS, "torg.codex.profile-purge.enabled=false")
                .run(context -> assertThat(context.getBean(CodexStatusProperties.class).link()).isEqualTo(ADDRESS));
    }

    @Test
    void aBlankAddressIsNoLink() {
        var properties = new CodexStatusProperties();
        assertThat(properties.link()).isNull();
        properties.setStatusUrl("   ");
        assertThat(properties.link()).isNull();
        properties.setStatusUrl(null);
        assertThat(properties.link()).isNull();
        properties.setStatusUrl(" " + ADDRESS + " ");
        assertThat(properties.link()).isEqualTo(ADDRESS);
    }

    @Test
    void noAddressWithoutARequestOrWithoutTheConfiguration() {
        assertThat(CodexStatus.url()).isNull();

        var context = new StaticWebApplicationContext();
        var request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        assertThat(CodexStatus.url()).isNull();

        request.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
        assertThat(CodexStatus.url()).isNull();
    }

    @Test
    void theFooterLinksTheConfiguredAddressInANewTabAndSaysSo() {
        request(ADDRESS);

        assertThat(CodexStatus.url()).isEqualTo(ADDRESS);
        assertThat(footer()).contains("href=\"" + ADDRESS + "\" target=\"_blank\" rel=\"noopener noreferrer\"")
                .contains("System Status<span class=\"visually-hidden\"> (opens in a new tab)</span>");
    }

    /** Every application has the same order (ADR-054). */
    @Test
    void theLinksOfTheFooterHaveTheSharedOrder() {
        request(ADDRESS);

        assertThat(footer()).containsSubsequence(
                "/articles/imprint", "/articles/terms-of-service", "/articles/data-protection", "ookie",
                "/articles/about", "/articles/changelog", ADDRESS);
    }

    @Test
    void theFooterShowsNoStatusLinkWithoutAnAddress() {
        request("");
        assertThat(footer()).doesNotContain("System Status", "_blank").contains("Changelog");

        request(null);
        assertThat(footer()).doesNotContain("System Status", "_blank");
    }
}
