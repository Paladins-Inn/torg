/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The shared settings of the DCIS and the Torg Codex stay the same (ADR-049 lazy connections, enum JSON, health details,
 * actuator endpoints); only the single sign-on differs.
 */
class DcisCodexCompatibleConfigurationTest {

    @TempDir
    Path tree;

    @Test
    void takesConnectionsLazily() {
        runner(null).run(context -> assertThat(context.getEnvironment().getProperty("spring.datasource.connection-fetch"))
                .isEqualTo("lazy"));
    }

    @Test
    void writesAndReadsEnumsWithToString() {
        runner(null).run(context -> {
            var environment = context.getEnvironment();
            assertThat(environment.getProperty("spring.jackson.datatype.enum.write-enums-using-to-string"))
                    .isEqualTo("true");
            assertThat(environment.getProperty("spring.jackson.datatype.enum.read-enums-using-to-string"))
                    .isEqualTo("true");
        });
    }

    @Test
    void showsHealthDetailsAndTheGroupsDetails() {
        runner(null).run(context -> {
            var environment = context.getEnvironment();
            assertThat(environment.getProperty("management.endpoint.health.show-details")).isEqualTo("always");
            assertThat(environment.getProperty("management.endpoint.health.group.liveness.show-details"))
                    .isEqualTo("always");
            assertThat(environment.getProperty("management.endpoint.health.group.readiness.show-details"))
                    .isEqualTo("always");
            assertThat(environment.getProperty("management.endpoint.loggers.access")).isEqualTo("read_only");
        });
    }

    @Test
    void exposesTheExtendedEndpointsByDefault() {
        runner(null).run(context -> assertThat(exposed(context.getEnvironment()))
                .containsExactly("info", "health", "metrics", "prometheus", "loggers"));
    }

    @Test
    void exposesNoLoggersButShutdownInKubernetes() throws IOException {
        Path database = Files.createDirectory(tree.resolve("database"));
        Files.writeString(database.resolve("jdbc-uri"), "jdbc:postgresql://localhost/dcis");
        Files.writeString(database.resolve("username"), "dcis");
        Files.writeString(database.resolve("password"), "secret");
        for (String name : List.of("sso", "encryption")) {
            Files.createDirectory(tree.resolve(name));
        }
        runner("k8s").withPropertyValues(
                        "dcis.k8s.database-path=" + database + "/",
                        "dcis.k8s.sso-path=" + tree.resolve("sso") + "/",
                        "dcis.k8s.encryption-path=" + tree.resolve("encryption") + "/")
                .run(context -> {
                    var environment = context.getEnvironment();
                    assertThat(exposed(environment))
                            .containsExactly("health", "info", "metrics", "prometheus", "shutdown");
                    assertThat(environment.getProperty("management.endpoint.shutdown.access")).isEqualTo("none");
                });
    }

    private static List<String> exposed(final org.springframework.core.env.Environment environment) {
        return Binder.get(environment).bind("management.endpoints.web.exposure.include", Bindable.listOf(String.class))
                .orElse(List.of());
    }

    private static ApplicationContextRunner runner(final String profiles) {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withInitializer(context ->
                        context.getEnvironment().setConversionService(new ApplicationConversionService()))
                .withInitializer(new ConfigDataApplicationContextInitializer());
        return profiles == null ? runner : runner.withPropertyValues("spring.profiles.active=" + profiles);
    }
}
