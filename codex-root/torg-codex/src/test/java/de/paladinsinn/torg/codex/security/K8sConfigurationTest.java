/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.actuate.autoconfigure.context.ShutdownEndpointAutoConfiguration;
import org.springframework.boot.actuate.context.ShutdownEndpoint;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies mounted Secret configuration, profile isolation and re-reading after a container restart.
 */
class K8sConfigurationTest {

    @TempDir
    private Path secrets;
    private Path database;
    private Path editorial;

    @BeforeEach
    void mountSecrets() throws IOException {
        database = Files.createDirectory(secrets.resolve("database"));
        editorial = Files.createDirectory(secrets.resolve("editorial"));
        Files.writeString(database.resolve("jdbc-uri"), "jdbc:postgresql://database:5432/app");
        Files.writeString(database.resolve("username"), "app");
        Files.writeString(database.resolve("password"), "database-test-password");
        Files.writeString(editorial.resolve("EDITORIAL_ISSUER"), "https://identity.example/realms/torg");
        Files.writeString(editorial.resolve("EDITORIAL_BROWSER_CLIENT_ID"), "editorial-browser");
        Files.writeString(editorial.resolve("EDITORIAL_BROWSER_CLIENT_SECRET"), "browser-test-secret");
        Files.writeString(editorial.resolve("EDITORIAL_API_AUDIENCE"), "editorial-api");
        Files.writeString(editorial.resolve("EDITORIAL_PROTECTION_CLIENT_SECRET"), "protection-test-secret");
    }

    @Test
    void readsDatabaseAndEditorialConfigurationFromMountedSecrets() {
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            var environment = context.getEnvironment();
            assertThat(environment.getActiveProfiles()).contains("k8s", "editorial");
            assertThat(environment.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://database:5432/app");
            assertThat(environment.getProperty("spring.datasource.username")).isEqualTo("app");
            assertThat(environment.getProperty("spring.datasource.password")).isEqualTo("database-test-password");
            String registration = "spring.security.oauth2.client.registration.";
            assertThat(environment.getProperty(registration + "editorial.client-id")).isEqualTo("editorial-browser");
            assertThat(environment.getProperty(registration + "editorial.client-secret")).isEqualTo("browser-test-secret");
            assertThat(environment.getProperty(registration + "editorial-protection.client-id")).isEqualTo("editorial-api");
            assertThat(environment.getProperty(registration + "editorial-protection.client-secret"))
                    .isEqualTo("protection-test-secret");
            assertThat(environment.getProperty("spring.security.oauth2.client.provider.keycloak.issuer-uri"))
                    .isEqualTo("https://identity.example/realms/torg");
            assertThat(environment.getProperty("spring.security.oauth2.resourceserver.jwt.audiences"))
                    .isEqualTo("editorial-api");
            assertThat(environment.getProperty("server.request.header.forwarded.strategy")).isEqualTo("framework");
            assertThat(environment.getProperty("management.endpoint.shutdown.access")).isEqualTo("none");
            assertThat(context).doesNotHaveBean(ShutdownEndpoint.class);
        });
    }

    @Test
    void readsRotatedCredentialsWhenTheApplicationStartsAgain() throws IOException {
        runner().run(context -> assertThat(context.getEnvironment().getProperty("spring.datasource.password"))
                .isEqualTo("database-test-password"));
        Files.writeString(database.resolve("password"), "rotated-database-test-password");
        Files.writeString(editorial.resolve("EDITORIAL_BROWSER_CLIENT_SECRET"), "rotated-browser-test-secret");
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getEnvironment().getProperty("spring.datasource.password"))
                    .isEqualTo("rotated-database-test-password");
            assertThat(context.getEnvironment().getProperty(
                    "spring.security.oauth2.client.registration.editorial.client-secret"))
                    .isEqualTo("rotated-browser-test-secret");
        });
    }

    @Test
    void refusesToStartWithoutTheMandatorySecretMount() {
        runner().withPropertyValues("torg.codex.k8s.editorial-path=" + secrets.resolve("missing") + "/")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void enablesShutdownOnlyWithTheWatchersDeploymentSetting() {
        runner().withPropertyValues("management.endpoint.shutdown.access=unrestricted")
                .run(context -> {
                    assertThat(context).hasNotFailed().hasSingleBean(ShutdownEndpoint.class);
                    assertThat(context.getEnvironment().getProperty("management.endpoint.shutdown.access"))
                            .isEqualTo("unrestricted");
                });
    }

    @Test
    void leavesNonKubernetesProfilesUnchanged() {
        new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getEnvironment().getActiveProfiles()).doesNotContain("k8s", "editorial");
                    assertThat(context.getEnvironment().getProperty("management.endpoint.shutdown.access")).isNull();
                    assertThat(context.getEnvironment().getProperty(
                            "spring.security.oauth2.client.registration.editorial.client-id")).isNull();
                });
    }

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withPropertyValues("spring.profiles.active=k8s",
                        "torg.codex.k8s.database-path=" + database + "/",
                        "torg.codex.k8s.editorial-path=" + editorial + "/")
                .withConfiguration(AutoConfigurations.of(ShutdownEndpointAutoConfiguration.class))
                .withInitializer(context ->
                        context.getEnvironment().setConversionService(new ApplicationConversionService()))
                .withInitializer(new ConfigDataApplicationContextInitializer());
    }
}
