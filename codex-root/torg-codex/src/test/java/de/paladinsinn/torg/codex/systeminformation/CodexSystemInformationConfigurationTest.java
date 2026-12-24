/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.systeminformation;

import de.paladinsinn.torg.core.content.systeminformation.TorgSystemInformationProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/** The caller of the admin pages exists only with the function switched on in a servlet web application. */
class CodexSystemInformationConfigurationTest {
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withUserConfiguration(Properties.class, CodexSystemInformationConfiguration.class);

    @Test
    void theCallerIsConfiguredWithTheAdminAuthority() {
        runner.withPropertyValues("torg.system-information.enabled=true",
                        "torg.system-information.admin-authority=ROLE_CHIEF_EDITOR")
                .run(context -> assertThat(context).hasSingleBean(CodexSystemInformationCallers.class));
    }

    @Test
    void withoutTheFunctionThereIsNoCaller() {
        runner.run(context -> assertThat(context).doesNotHaveBean(CodexSystemInformationCallers.class));
        runner.withPropertyValues("torg.system-information.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(CodexSystemInformationCallers.class));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(TorgSystemInformationProperties.class)
    static class Properties {
    }
}
