/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.security;

import de.paladinsinn.torg.cen.CenApplication;
import de.paladinsinn.torg.cen.NoKeycloakAdmin;
import de.paladinsinn.torg.core.test.ui.OidcStandIn;
import de.paladinsinn.torg.core.test.ui.Persona;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The sessions of the editors in Redis (ADR-027, ADR-065): with the profile {@code redis}, a second instance of CEN takes
 * the session of an editor who signed in at the first one, also after the first one stopped. So several replicas work,
 * and a restart signs nobody out. Readers get no session.
 */
@Testcontainers
class CenRedisSessionIT {
    private static final int REDIS_PORT = 6379;
    private static final Persona EDITOR = new Persona("syn-redis-editor", "syn-redis-editor", "SYN Redis Editor",
            List.of("/cen/editor/synthetic-faction"));

    @Container
    private static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(REDIS_PORT);

    /** An own database: a stopped instance must not touch the shared one of the other tests. */
    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:19-alpine")).withInitScript("cen-schema.sql");

    private static ConfigurableApplicationContext start(final OidcStandIn sso) {
        String registration = "--spring.security.oauth2.client.registration.sso.";
        return new SpringApplicationBuilder(CenApplication.class, NoKeycloakAdmin.class)
                .run("--spring.profiles.active=redis", "--server.port=0", "--spring.jmx.enabled=false",
                        "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                        "--spring.datasource.username=" + POSTGRES.getUsername(),
                        "--spring.datasource.password=" + POSTGRES.getPassword(),
                        "--spring.data.redis.host=" + REDIS.getHost(),
                        "--spring.data.redis.port=" + REDIS.getMappedPort(REDIS_PORT),
                        registration + "provider=sso", registration + "client-id=cen",
                        registration + "client-secret=syn", registration + "scope=openid,profile",
                        registration + "authorization-grant-type=authorization_code",
                        "--spring.security.oauth2.client.provider.sso.issuer-uri=" + sso.issuerUri(),
                        "--spring.security.oauth2.client.provider.sso.user-name-attribute=preferred_username",
                        "--spring.security.oauth2.resourceserver.jwt.issuer-uri=" + sso.issuerUri());
    }

    private static HttpResponse<String> get(final HttpClient browser, final ConfigurableApplicationContext instance,
                                            final String path) throws Exception {
        String port = instance.getEnvironment().getProperty("local.server.port");
        return browser.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void anotherInstanceTakesTheSessionOfAnEditorAlsoAfterARestart() throws Exception {
        HttpClient browser = HttpClient.newBuilder().cookieHandler(new CookieManager())
                .followRedirects(HttpClient.Redirect.NORMAL).build();
        try (OidcStandIn sso = OidcStandIn.start("redis-test"); ConfigurableApplicationContext second = start(sso)) {
            sso.prepareLogin(EDITOR, "cen");
            StringRedisTemplate redis = second.getBean(StringRedisTemplate.class);
            try (ConfigurableApplicationContext first = start(sso)) {
                assertThat(get(browser, first, "/").statusCode()).isEqualTo(200);
                assertThat(redis.keys("spring:session:*")).isEmpty();

                HttpResponse<String> signedIn = get(browser, first, "/oauth2/authorization/sso");
                assertThat(signedIn.statusCode()).isEqualTo(200);
                assertThat(get(browser, first, "/editor").body()).contains("Synthetic Faction");
                assertThat(redis.keys("spring:session:*")).isNotEmpty();
                sso.prepareLogin(Persona.anonymous(), "cen");
                assertThat(get(browser, second, "/editor").statusCode()).isEqualTo(200);
            }
            assertThat(get(browser, second, "/editor").body()).contains("Synthetic Faction");
        }
    }
}
