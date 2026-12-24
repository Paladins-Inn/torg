/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.autoconfigure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.boot.diagnostics.FailureAnalyzer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;

/** Mail delivery without {@code spring.mail.host} fails the start with a clear message (ADR-055). */
@ExtendWith(OutputCaptureExtension.class)
class MailSenderMissingTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgNotificationsAutoConfiguration.class,
                    MailSenderAutoConfiguration.class));

    @Test
    void theStartFailsWithAnExceptionThatNamesTheMissingProperty() {
        runner.withPropertyValues("torg.notifications.mail.enabled=true").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasRootCauseInstanceOf(MailSenderMissingException.class)
                    .rootCause().hasMessageContaining("spring.mail.host");
        });
    }

    @Test
    void theStartSucceedsWithTheHostSet() {
        runner.withPropertyValues("torg.notifications.mail.enabled=true", "spring.mail.host=localhost")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(JavaMailSender.class);
                });
    }

    @Test
    void withMailDisabledNoHostIsNeeded() {
        runner.run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void theAnalyzerIsRegisteredInSpringFactories() throws java.io.IOException {
        var factories = new org.springframework.core.io.ClassPathResource("META-INF/spring.factories");

        assertThat(factories.getContentAsString(java.nio.charset.StandardCharsets.UTF_8))
                .contains(FailureAnalyzer.class.getName(), MailSenderMissingFailureAnalyzer.class.getName());
    }

    @Test
    void theAnalysisNamesThePropertyAndTheWayOut() {
        FailureAnalysis analysis = new MailSenderMissingFailureAnalyzer()
                .analyze(new IllegalStateException("wrapped", new MailSenderMissingException()));

        assertThat(analysis).isNotNull();
        assertThat(analysis.getDescription()).contains("spring.mail.host", "torg.notifications.mail.enabled");
        assertThat(analysis.getAction()).contains("spring.mail.host", "torg.notifications.mail.enabled=false");
    }

    @Test
    void anotherFailureIsNotAnalysed() {
        assertThat(new MailSenderMissingFailureAnalyzer().analyze(new IllegalStateException("other"))).isNull();
    }

    @Test
    void theStartLogsTheAnalysisAtErrorLevel(CapturedOutput output) {
        var application = new SpringApplication(MinimalApplication.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        application.setDefaultProperties(java.util.Map.of("torg.notifications.mail.enabled", "true",
                "spring.main.banner-mode", "off"));

        try {
            application.run();
        } catch (Exception expected) {
            assertThat(expected).hasRootCauseInstanceOf(MailSenderMissingException.class);
        }

        assertThat(output.getAll()).contains("APPLICATION FAILED TO START", "spring.mail.host",
                "torg.notifications.mail.enabled=false");
    }

    /** An application with the auto-configuration of the notifications and of the mail sender. */
    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration(excludeName = "org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration")
    static class MinimalApplication {
    }
}
