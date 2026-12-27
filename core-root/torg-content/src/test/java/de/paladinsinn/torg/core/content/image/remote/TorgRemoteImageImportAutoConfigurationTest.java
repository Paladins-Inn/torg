/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.remote;

import de.paladinsinn.torg.core.application.image.RemoteImageImport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.net.InetAddress;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The opt-in of the image import (ADR-042): off by default, on with the property and Apache HttpClient 5, and a start
 * that fails with a clear message if the property is set without the library.
 */
class TorgRemoteImageImportAutoConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgRemoteImageImportAutoConfiguration.class));

    @Test
    void theImportIsOffByDefault() {
        runner.run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(RemoteImageImport.class)
                .doesNotHaveBean(PublicAddressPolicy.class));
        runner.withPropertyValues("torg.images.remote-import.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(RemoteImageImport.class));
    }

    @Test
    void thePropertyEnablesTheImportWithTheConfiguredLimits() {
        runner.withPropertyValues("torg.images.remote-import.enabled=true",
                        "torg.images.remote-import.blocked-networks=93.184.0.0/16",
                        "torg.images.remote-import.max-redirects=1", "torg.images.max-size=2KB")
                .run(context -> {
                    assertThat(context).hasNotFailed().hasSingleBean(SafeRemoteImageFetcher.class);
                    assertThat(context.getBean(RemoteImageImportProperties.class).getMaxRedirects()).isEqualTo(1);
                    assertThat(context.getBean(PublicAddressPolicy.class)
                            .isPublic(InetAddress.getByName("93.184.1.1"))).isFalse();
                });
    }

    @Test
    void theStartFailsIfTheLibraryIsMissing() {
        runner.withPropertyValues("torg.images.remote-import.enabled=true")
                .withClassLoader(new FilteredClassLoader("org.apache.hc.client5"))
                .run(context -> assertThat(context).hasFailed().getFailure().rootCause()
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessageContaining("org.apache.httpcomponents.client5:httpclient5"));
    }
}
