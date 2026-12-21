/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.imagetest;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Stands in for an application with its own explicit {@code @EntityScan}/{@code @EnableJpaRepositories}: the
 * torg-images auto-configuration must add to them instead of replacing them. It lives outside the
 * {@code de.paladinsinn.torg.core.content.image} package on purpose.
 */
@SpringBootConfiguration
@EnableAutoConfiguration
@EntityScan(basePackageClasses = ProbeEntity.class)
@EnableJpaRepositories(basePackageClasses = ProbeRepository.class)
public class ImagesTestApplication {
}
