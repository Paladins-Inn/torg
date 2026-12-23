/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data;

import de.paladinsinn.torg.dcis.data.crypto.FieldEncryption;
import de.paladinsinn.torg.dcis.data.crypto.FieldEncryptionProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import java.security.SecureRandom;

/**
 * Spring configuration of the DCIS persistence, imported by {@link EnableDcisData}.
 */
@Configuration
@ComponentScan({"de.paladinsinn.torg.dcis.data.mapper"})
@EntityScan({"de.paladinsinn.torg.dcis.data.model"})
@EnableJpaRepositories({"de.paladinsinn.torg.dcis.data.repository"})
@EnableConfigurationProperties(FieldEncryptionProperties.class)
public class DcisDataConfiguration {
    /**
     * The source of the initialisation vectors of the field encryption, a bean so that a test can replace it.
     *
     * @return a cryptographically strong random number generator.
     */
    @Bean
    public SecureRandom fieldEncryptionRandom() {
        return new SecureRandom();
    }

    /**
     * The encryption of sensitive fields (ADR-009); Hibernate injects it into {@code EncryptedStringConverter}.
     *
     * @param properties the configured keys.
     * @param random     the source of the initialisation vectors.
     * @return the field encryption.
     */
    @Bean
    public FieldEncryption fieldEncryption(final FieldEncryptionProperties properties, final SecureRandom random) {
        return new FieldEncryption(properties, random);
    }
}
