/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Registers the configuration of the layout of the DCIS pages, which {@link DcisViewMapper} reads.
 *
 * @author klenkes74
 * @since 4.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DcisWebProperties.class)
public class DcisWebConfiguration {
}
