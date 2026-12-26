/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.securitytest;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Stands in for an application with its own explicit {@code @EntityScan}/{@code @EnableJpaRepositories} that enables
 * torg-security: the persistence of torg-security must add to these scans instead of replacing them. It lives outside
 * the package {@code de.paladinsinn.torg.core.security} on purpose.
 */
@SpringBootConfiguration
@EnableAutoConfiguration
@EntityScan(basePackageClasses = SecurityProbeEntity.class)
@EnableJpaRepositories(basePackageClasses = SecurityProbeRepository.class)
public class SecurityPersistenceTestApplication {
}
