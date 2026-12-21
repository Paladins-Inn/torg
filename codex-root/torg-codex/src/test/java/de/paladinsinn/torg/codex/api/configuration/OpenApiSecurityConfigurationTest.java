/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.junit.jupiter.api.Test;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.web.method.HandlerMethod;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The customizer lists "no key" before the DriveThruRPG API key for marked operations only, so the key is optional
 * in the OpenAPI document.
 */
class OpenApiSecurityConfigurationTest {

    private final OperationCustomizer customizer = new OpenApiSecurityConfiguration()
            .optionalDriveThruApiKeyCustomizer();

    @Test
    void anOperationOfAMarkedControllerAcceptsNoKeyOrTheKey() throws Exception {
        Operation result = customize(new MarkedController(), "read");

        assertOptionalKey(result.getSecurity());
    }

    @Test
    void aMarkedOperationOfAnOtherwiseUnmarkedControllerAcceptsNoKeyOrTheKey() throws Exception {
        Operation result = customize(new UnmarkedController(), "readWithKey");

        assertOptionalKey(result.getSecurity());
    }

    @Test
    void anUnmarkedOperationKeepsItsSecurityUntouched() throws Exception {
        Operation result = customize(new UnmarkedController(), "read");

        assertThat(result.getSecurity()).isNull();
    }

    private void assertOptionalKey(final List<SecurityRequirement> security) {
        assertThat(security).hasSize(2);
        assertThat(security.get(0)).isEmpty();
        assertThat(security.get(1)).containsOnlyKeys(OpenApiSecurityConfiguration.DRIVE_THRU_API_KEY);
    }

    private Operation customize(final Object controller, final String method) throws Exception {
        return customizer.customize(new Operation(), new HandlerMethod(controller, method));
    }

    @OptionalDriveThruApiKey
    static class MarkedController {
        public void read() {
            // handler stub
        }
    }

    static class UnmarkedController {
        public void read() {
            // handler stub
        }

        @OptionalDriveThruApiKey
        public void readWithKey() {
            // handler stub
        }
    }

}
