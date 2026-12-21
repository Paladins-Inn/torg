/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The session cookie of the real servlet container carries {@code SameSite=Lax}, so browsers do not send it with POST
 * requests of other sites (ADR-043). The configuration of the server is the subject, so the test runs a server of its
 * own (ADR-050).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class DcisSessionCookieIT {
    @LocalServerPort
    private int port;

    @Test
    void theSessionCookieOfTheFactionSelectionIsSameSiteLax() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/faction"))
                .header(HttpHeaders.CONTENT_TYPE, "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("faction=delphi-council"))
                .build();

        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());

            assertThat(response.statusCode()).isEqualTo(303);
            assertThat(response.headers().firstValue(HttpHeaders.LOCATION)).hasValueSatisfying(
                    location -> assertThat(location).endsWith("/operative"));
            assertThat(response.headers().allValues(HttpHeaders.SET_COOKIE))
                    .anySatisfy(cookie -> assertThat(cookie).startsWith("JSESSIONID=").contains("SameSite=Lax")
                            .contains("HttpOnly"));
        }
    }
}
