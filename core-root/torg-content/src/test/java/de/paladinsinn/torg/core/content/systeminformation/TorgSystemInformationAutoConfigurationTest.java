/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The system information is opt-in (ADR-059): an application that has not enabled it, and therefore has not included
 * its changelog, gets none of its beans and no entity. The wiring of the enabled function is tested in
 * {@link TorgSystemInformationIT}.
 */
class TorgSystemInformationAutoConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgSystemInformationAutoConfiguration.class));

    @Test
    void isOffByDefault() {
        runner.run(context -> assertThat(context).doesNotHaveBean(SystemInformationQuery.class)
                .doesNotHaveBean(SystemInformationBar.class)
                .doesNotHaveBean(TorgSystemInformationProperties.class));
        runner.withPropertyValues("torg.system-information.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(SystemInformationQuery.class));
    }

    @Test
    void thePropertiesHaveTheirDefaults() {
        var properties = new TorgSystemInformationProperties();

        assertThat(properties.isEnabled()).isFalse();
        assertThat(properties.getApiPath()).isEqualTo("/api/system-information");
        assertThat(properties.getAdminAuthority()).isEqualTo("ROLE_ADMIN");
        assertThat(properties.getLanguages()).isEqualTo(List.of("en", "de", "fr", "es"));
        assertThat(properties.getDefaultLanguage()).isEqualTo("en");
        assertThat(properties.getMaxTextLength()).isEqualTo(5000);
        assertThat(properties.getCacheTtl()).isEqualTo(Duration.ofSeconds(30));
        assertThat(TorgSystemInformationProperties.MAX_CACHE_TTL).isEqualTo(Duration.ofSeconds(60));
    }
}
