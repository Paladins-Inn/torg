/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.systeminformation;

import de.paladinsinn.torg.core.content.systeminformation.TorgSystemInformationProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Beans of the Torg Codex around the system information of {@code torg-content} (ADR-059). The auto-configuration of
 * {@code torg-content} creates the use cases, the bar, and the REST API; this class adds the caller of the admin pages.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = TorgSystemInformationProperties.PREFIX, name = "enabled", havingValue = "true")
class CodexSystemInformationConfiguration {
    @Bean
    CodexSystemInformationCallers codexSystemInformationCallers(final TorgSystemInformationProperties properties) {
        return new CodexSystemInformationCallers(properties);
    }
}
