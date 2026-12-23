/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;

/**
 * Registers the {@link ReadOnlyDataSourcePostProcessor} (ADR-049). It needs {@code spring.datasource.connection-fetch}
 * set to {@code lazy}, so that Spring Boot wraps the data source in the lazy connection proxy. The properties have the
 * prefix {@value ReadOnlyDataSourceProperties#PREFIX}.
 */
@AutoConfiguration
@ConditionalOnClass({HikariDataSource.class, LazyConnectionDataSourceProxy.class})
@ConditionalOnProperty(prefix = ReadOnlyDataSourceProperties.PREFIX, name = "enabled", matchIfMissing = true)
public class TorgPersistenceAutoConfiguration {
    private TorgPersistenceAutoConfiguration() {
        // Only a static factory method of a post processor: the class is never instantiated.
    }

    /**
     * A static factory method: a post processor must exist before the beans that it processes. It binds the properties
     * itself, because the configuration class is not available at that time.
     */
    @Bean
    static ReadOnlyDataSourcePostProcessor readOnlyDataSourcePostProcessor(final Environment environment) {
        return new ReadOnlyDataSourcePostProcessor(Binder.get(environment)
                .bindOrCreate(ReadOnlyDataSourceProperties.PREFIX, ReadOnlyDataSourceProperties.class),
                HikariDataSource::new);
    }
}
