/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.content.image.remote.RemoteImageImportProperties;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The former settings {@code dcis.factions.images.import.*} keep working for the shared image import (ADR-042): their
 * blocked networks are added in every form of a Spring property, and their other limits apply where the new name is not
 * set. All networks are synthetic.
 */
class LegacyImageImportPropertiesTest {
    private static StandardEnvironment environment(final Map<String, Object> properties) {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("test", properties));
        return environment;
    }

    private static RemoteImageImportProperties merged(final StandardEnvironment environment,
                                                      final List<String> current) {
        RemoteImageImportProperties properties = new RemoteImageImportProperties();
        properties.setBlockedNetworks(new ArrayList<>(current));
        Object result = new LegacyImageImportProperties(environment).postProcessAfterInitialization(properties, "p");
        assertThat(result).isSameAs(properties);
        return properties;
    }

    @Test
    void aScalarFormerNetworkIsAdded() {
        assertThat(merged(environment(Map.of("dcis.factions.images.import.blocked-networks", "10.42.0.0/16")),
                List.of("10.96.0.0/12")).getBlockedNetworks()).containsExactly("10.96.0.0/12", "10.42.0.0/16");
    }

    @Test
    void aCommaSeparatedFormerListIsAdded() {
        assertThat(merged(environment(Map.of("dcis.factions.images.import.blocked-networks",
                "10.42.0.0/16,10.43.0.0/16")), List.of()).getBlockedNetworks())
                .containsExactly("10.42.0.0/16", "10.43.0.0/16");
    }

    @Test
    void indexedFormerKeysAreAddedWithoutDuplicates() {
        assertThat(merged(environment(Map.of("dcis.factions.images.import.blocked-networks[0]", "10.42.0.0/16",
                "dcis.factions.images.import.blocked-networks[1]", "10.96.0.0/12")), List.of("10.96.0.0/12"))
                .getBlockedNetworks()).containsExactly("10.96.0.0/12", "10.42.0.0/16");
    }

    @Test
    void environmentVariablesOfTheFormerNamesAreAdded() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new SystemEnvironmentPropertySource("test-systemEnvironment", Map.of(
                "DCIS_FACTIONS_IMAGES_IMPORT_BLOCKEDNETWORKS_0_", "10.42.0.0/16",
                "DCIS_FACTIONS_IMAGES_IMPORT_BLOCKEDNETWORKS_1_", "10.43.0.0/16",
                "DCIS_FACTIONS_IMAGES_IMPORT_MAXREDIRECTS", "1")));

        RemoteImageImportProperties properties = merged(environment, List.of());

        assertThat(properties.getBlockedNetworks()).containsExactly("10.42.0.0/16", "10.43.0.0/16");
        assertThat(properties.getMaxRedirects()).isEqualTo(1);
    }

    @Test
    void theOtherFormerLimitsApplyOnlyWhereTheNewNameIsNotSet() {
        RemoteImageImportProperties properties = merged(environment(Map.of(
                "dcis.factions.images.import.allowed-ports[0]", "443",
                "dcis.factions.images.import.allowed-ports[1]", "8443",
                "dcis.factions.images.import.connect-timeout", "1s",
                "dcis.factions.images.import.read-timeout", "2s",
                "dcis.factions.images.import.total-timeout", "4s",
                "dcis.factions.images.import.max-redirects", "2",
                "torg.images.remote-import.read-timeout", "7s")), List.of());

        assertThat(properties.getAllowedPorts()).containsExactly(443, 8443);
        assertThat(properties.getConnectTimeout()).isEqualTo(Duration.ofSeconds(1));
        // The new name wins; the bound value itself comes from the binding of the properties, not from the merge.
        assertThat(properties.getReadTimeout()).isEqualTo(Duration.ofSeconds(5));
        assertThat(properties.getTotalTimeout()).isEqualTo(Duration.ofSeconds(4));
        assertThat(properties.getMaxRedirects()).isEqualTo(2);
    }

    @Test
    void withoutFormerNamesNothingChangesAndOtherBeansPassThrough() {
        RemoteImageImportProperties properties = merged(environment(Map.of()), List.of("10.96.0.0/12"));

        assertThat(properties.getBlockedNetworks()).containsExactly("10.96.0.0/12");
        assertThat(properties.getAllowedPorts()).containsExactly(443);
        assertThat(properties.getMaxRedirects()).isEqualTo(3);
        Object other = new Object();
        assertThat(new LegacyImageImportProperties(environment(Map.of())).postProcessAfterInitialization(other, "o"))
                .isSameAs(other);
    }
}
