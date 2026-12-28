/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.message;

import de.paladinsinn.torg.core.application.message.ToastTexts;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** The option of an application for the results of a request that makes several changes (ADR-024). */
class TorgMessagesAutoConfigurationTest {
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgMessagesAutoConfiguration.class))
            .withBean(ToastTexts.class, () -> (code, arguments, locale) -> Optional.of(code));

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static String twoResults(final ApplicationContext context) {
        var request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        context.publishEvent(UserToastRequested.of(UserToastRequested.Severity.SUCCESS, "first"));
        context.publishEvent(UserToastRequested.of(UserToastRequested.Severity.SUCCESS, "second"));
        var response = new MockHttpServletResponse();
        context.getBean(UserToasts.class).answer(request, response, Locale.ENGLISH);
        return response.getHeader(UserToasts.HX_TRIGGER);
    }

    @Test
    void aRequestShowsItsFirstResultOnlyUnlessTheApplicationWantsAllOfThem() {
        runner.run(context -> assertThat(twoResults(context)).contains("first").doesNotContain("second"));
        runner.withPropertyValues("torg.messages.all-results=true")
                .run(context -> assertThat(twoResults(context)).containsSubsequence("first", "second"));
    }
}
