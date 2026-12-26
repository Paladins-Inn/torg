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
 * Verifies the Kubernetes configuration of the microservice Helm chart (ADR-027): the Spring configuration files in
 * {@code /etc/spring} (profiles {@code k8s}, {@code jdbc}, and {@code sso}), profile isolation, and re-reading after a
 * container restart.
 */
class K8sConfigurationTest {

    private static final String REGISTRATION = "spring.security.oauth2.client.registration.";

    /** Stands in for {@code /etc/spring}, the projected volume of the chart. */
    @TempDir
    private Path springConfig;

    @BeforeEach
    void mountChartFiles() throws IOException {
        Files.writeString(springConfig.resolve("application-k8s.yaml"), """
                server:
                  shutdown: graceful
                  request:
                    header:
                      forwarded:
                        strategy: framework
                management:
                  server:
                    port: 9091
                  endpoint:
                    shutdown:
                      access: none
                  endpoints:
                    web:
                      exposure:
                        include: health, info, metrics, prometheus, shutdown
                """);
        writeJdbc("database-test-password");
        writeSso("sso-test-secret");
    }

    @Test
    void readsTheChartFiles() {
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            var environment = context.getEnvironment();
            assertThat(environment.getActiveProfiles()).contains("k8s", "jdbc", "sso");
            assertThat(environment.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://database:5432/app");
            assertThat(environment.getProperty("spring.datasource.username")).isEqualTo("app");
            assertThat(environment.getProperty("spring.datasource.password")).isEqualTo("database-test-password");
            assertThat(environment.getProperty("spring.datasource.hikari.schema")).isEqualTo("codex");
            assertThat(environment.getProperty(REGISTRATION + "sso.client-id")).isEqualTo("torg-codex");
            assertThat(environment.getProperty(REGISTRATION + "sso.client-secret")).isEqualTo("sso-test-secret");
            assertThat(environment.getProperty(REGISTRATION + "sso.redirect-uri"))
                    .isEqualTo("{baseUrl}/admin/login/oauth2/code/sso");
            assertThat(environment.getProperty(REGISTRATION + "sso.client-authentication-method"))
                    .isEqualTo("client_secret_post");
            assertThat(environment.getProperty(REGISTRATION + "editorial-protection.client-id")).isNull();
            assertThat(environment.getProperty("spring.security.oauth2.client.provider.sso.issuer-uri"))
                    .isEqualTo("https://identity.example/realms/torg");
            assertThat(environment.getProperty("spring.security.oauth2.resourceserver.jwt.issuer-uri"))
                    .isEqualTo("https://identity.example/realms/torg");
            assertThat(environment.getProperty("spring.security.oauth2.resourceserver.jwt.audiences[0]"))
                    .isEqualTo("torg-codex");
            assertThat(environment.getProperty("kp.sso.groups-claim")).isEqualTo("groups");
            assertThat(environment.getProperty("kp.sso.role-group-parent")).isEqualTo("torg-codex");
            assertThat(environment.getProperty("server.request.header.forwarded.strategy")).isEqualTo("framework");
            assertThat(environment.getProperty("management.server.port")).isEqualTo("9091");
            assertThat(environment.getProperty("management.endpoint.shutdown.access")).isEqualTo("none");
            assertThat(context).doesNotHaveBean(ShutdownEndpoint.class);
        });
    }

    @Test
    void keepsTheManagementPortWithoutTheChartsSetting() throws IOException {
        Files.writeString(springConfig.resolve("application-k8s.yaml"), "server:\n  shutdown: graceful\n");

        runner().run(context -> assertThat(context.getEnvironment().getProperty("management.server.port"))
                .isEqualTo("8081"));
    }

    @Test
    void readsRotatedCredentialsWhenTheApplicationStartsAgain() throws IOException {
        runner().run(context -> assertThat(context.getEnvironment().getProperty("spring.datasource.password"))
                .isEqualTo("database-test-password"));
        writeJdbc("rotated-database-test-password");
        writeSso("rotated-sso-test-secret");
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getEnvironment().getProperty("spring.datasource.password"))
                    .isEqualTo("rotated-database-test-password");
            assertThat(context.getEnvironment().getProperty(REGISTRATION + "sso.client-secret"))
                    .isEqualTo("rotated-sso-test-secret");
        });
    }

    @Test
    void enablesShutdownOnlyWithTheWatchersDeploymentSetting() throws IOException {
        Files.writeString(springConfig.resolve("application-k8s.yaml"), """
                management:
                  endpoint:
                    shutdown:
                      access: unrestricted
                  endpoints:
                    web:
                      exposure:
                        include: health, info, metrics, prometheus, shutdown
                """);

        runner().run(context -> {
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
                    assertThat(context.getEnvironment().getActiveProfiles()).doesNotContain("k8s", "sso");
                    assertThat(context.getEnvironment().getProperty("management.server.port")).isNull();
                    assertThat(context.getEnvironment().getProperty("management.endpoint.shutdown.access")).isNull();
                    assertThat(context.getEnvironment().getProperty(REGISTRATION + "sso.client-id")).isNull();
                });
    }

    private void writeJdbc(final String password) throws IOException {
        Files.writeString(springConfig.resolve("application-jdbc.yaml"), """
                spring:
                  datasource:
                    url: jdbc:postgresql://database:5432/app
                    username: app
                    password: %s
                """.formatted(password));
    }

    /** The application-sso.yaml of the microservice Helm chart 4.0.0-alpha.8 (sso.enabled), the only SSO source. */
    private void writeSso(final String secret) throws IOException {
        Files.writeString(springConfig.resolve("application-sso.yaml"), """
                spring:
                  security:
                    oauth2:
                      client:
                        registration:
                          sso:
                            provider: sso
                            client-id: torg-codex
                            client-secret: %s
                            client-authentication-method: client_secret_post
                            authorization-grant-type: authorization_code
                            redirect-uri: "{baseUrl}/admin/login/oauth2/code/sso"
                            scope: [openid, profile, email, roles]
                        provider:
                          sso:
                            issuer-uri: https://identity.example/realms/torg
                            user-name-attribute: preferred_username
                      resourceserver:
                        jwt:
                          issuer-uri: https://identity.example/realms/torg
                          audiences: [torg-codex]
                kp:
                  sso:
                    groups-claim: groups
                    role-group-parent: torg-codex
                """.formatted(secret));
    }

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                // as the chart: SPRING_PROFILES_INCLUDE and SPRING_CONFIG_ADDITIONAL_LOCATION
                .withPropertyValues("spring.profiles.include=k8s,jdbc,sso",
                        "spring.config.additional-location=file:" + springConfig + "/")
                .withConfiguration(AutoConfigurations.of(ShutdownEndpointAutoConfiguration.class))
                .withInitializer(context ->
                        context.getEnvironment().setConversionService(new ApplicationConversionService()))
                .withInitializer(new ConfigDataApplicationContextInitializer());
    }
}
