/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The configuration of the layout binds {@code dcis.status-url} and is empty by default, next to other {@code dcis.*}
 * settings that belong to other classes.
 */
class DcisWebConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(DcisWebConfiguration.class);

    @Test
    void theStatusAddressIsEmptyByDefault() {
        runner.run(context -> assertThat(context.getBean(DcisWebProperties.class).getStatusUrl()).isEmpty());
    }

    @Test
    void theStatusAddressIsBoundFromTheProperty() {
        runner.withPropertyValues("dcis.status-url=https://status.example.test/synthetic",
                        "dcis.profile-purge.enabled=false")
                .run(context -> assertThat(context.getBean(DcisWebProperties.class).getStatusUrl())
                        .isEqualTo("https://status.example.test/synthetic"));
    }
}
