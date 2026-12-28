/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.status;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Registers the configuration of the link to the status page, which the layout reads through {@link CodexStatus}.
 *
 * @author klenkes74
 * @since 3.2.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CodexStatusProperties.class)
public class CodexStatusConfiguration {
}
