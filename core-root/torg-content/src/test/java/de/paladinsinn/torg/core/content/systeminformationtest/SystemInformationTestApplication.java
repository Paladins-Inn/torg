/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformationtest;

import de.paladinsinn.torg.core.content.imagetest.ProbeEntity;
import de.paladinsinn.torg.core.content.imagetest.ProbeRepository;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Stands in for an application with its own explicit {@code @EntityScan}/{@code @EnableJpaRepositories} that enables
 * the system information: its auto-configuration must add to them instead of replacing them. It lives outside the
 * package {@code de.paladinsinn.torg.core.content.systeminformation} on purpose.
 */
@SpringBootConfiguration
@EnableAutoConfiguration
@EntityScan(basePackageClasses = ProbeEntity.class)
@EnableJpaRepositories(basePackageClasses = ProbeRepository.class)
public class SystemInformationTestApplication {
}
