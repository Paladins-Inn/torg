/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.PropertySourcesPlaceholdersResolver;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * Reads a configuration file of the DCIS from the class path for the tests of its configuration, without a Spring
 * context.
 */
public final class DcisConfigurationFiles {
    private DcisConfigurationFiles() {
    }

    /**
     * @param file the name of the file, for example {@code application.yaml}.
     * @return the binder over the first document of the file; it resolves placeholders.
     */
    public static Binder binder(final String file) {
        try {
            List<PropertySource<?>> documents = new YamlPropertySourceLoader().load(file, new ClassPathResource(file));
            StandardEnvironment environment = new StandardEnvironment();
            environment.getPropertySources().addFirst(documents.getFirst());
            return new Binder(ConfigurationPropertySources.get(environment),
                    new PropertySourcesPlaceholdersResolver(environment));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
