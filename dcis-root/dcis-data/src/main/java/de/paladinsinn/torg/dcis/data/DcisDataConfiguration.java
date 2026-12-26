/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Spring configuration of the DCIS persistence, imported by {@link EnableDcisData}. The user profiles, their roles,
 * their API keys, and the field encryption belong to torg-security (ADR-064); the DCIS keeps only the blacklists and the
 * commander factions of the profiles.
 */
@Configuration
@ComponentScan({"de.paladinsinn.torg.dcis.data.mapper"})
@EntityScan({"de.paladinsinn.torg.dcis.data.model"})
@EnableJpaRepositories({"de.paladinsinn.torg.dcis.data.repository"})
public class DcisDataConfiguration {
}
